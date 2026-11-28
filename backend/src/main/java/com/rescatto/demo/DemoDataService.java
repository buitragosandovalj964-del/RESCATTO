package com.rescatto.demo;

import com.rescatto.auth.AuthService;
import com.rescatto.auth.RegisterRequest;
import com.rescatto.auth.RegisterRole;
import com.rescatto.business.BusinessRequest;
import com.rescatto.business.BusinessResponse;
import com.rescatto.business.BusinessService;
import com.rescatto.business.BusinessVerificationService;
import com.rescatto.demo.DemoCatalog.DemoBusiness;
import com.rescatto.demo.DemoCatalog.Product;
import com.rescatto.listing.ListingRequest;
import com.rescatto.listing.ListingService;
import com.rescatto.reservation.ClientReservationResponse;
import com.rescatto.reservation.ReservationExpirationService;
import com.rescatto.reservation.ReservationService;
import com.rescatto.reservation.ReserveRequest;
import com.rescatto.user.ClientType;
import com.rescatto.user.NoShowRestrictionService;
import com.rescatto.user.Role;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Carga de datos de demostración usando los SERVICIOS REALES (no SQL directo de negocio): así reservas,
 * inventarios, notificaciones e indicadores cuadran como en producción. Lo único que se escribe con SQL es el
 * corrimiento de fechas para fabricar historia (una reserva no se puede "recoger ayer" por la API).
 *
 * <p>Diseño para máquinas con CPU mínima: pocos registros (configurable), pausas entre pasos, semilla fija y una
 * marca de "carga completa" en app_metadata. Si una carga anterior quedó a medias, se detecta, se borran SOLO las
 * filas demo (correos @demo.rescatto.app) y se rehace.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemoDataService {

    private static final String STATUS_KEY = "demo_seed_status";
    private static final String COMPLETE = "COMPLETE";
    private static final long THROTTLE_MILLIS = 15;

    private final DemoProperties properties;
    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final BusinessService businessService;
    private final BusinessVerificationService verificationService;
    private final ListingService listingService;
    private final ReservationService reservationService;
    private final ReservationExpirationService expirationService;
    private final NoShowRestrictionService restrictionService;
    private final Clock clock;

    /** Idempotente: si la carga ya está completa no hace nada; si quedó incompleta, la rehace. */
    public synchronized boolean seedIfNeeded() {
        if (COMPLETE.equals(status())) {
            log.info("Datos de demostración ya cargados; no se repite la carga.");
            return false;
        }
        if (demoUsersExist()) {
            log.warn("Se encontró una carga de demostración incompleta; se limpia y se rehace.");
            cleanDemoData();
        }
        long started = System.currentTimeMillis();
        setStatus("RUNNING");
        seed();
        setStatus(COMPLETE);
        log.info("Datos de demostración listos en {} ms.", System.currentTimeMillis() - started);
        return true;
    }

    private void seed() {
        Random random = new Random(42); // semilla fija: la demo siempre se ve igual
        UUID adminId = createAdmin();

        List<ClientAccount> clients = createClients();
        List<BusinessAccount> businesses = createBusinesses(adminId);
        List<BusinessAccount> verified = businesses.stream().filter(BusinessAccount::verified).toList();

        for (int daysAgo = Math.max(1, properties.days()); daysAgo >= 1; daysAgo--) {
            buildHistoryDay(daysAgo, verified, clients, random);
        }
        // Las inasistencias de la historia no deben dejar a nadie bloqueado en la demo.
        jdbc.update("UPDATE app_user SET no_show_count = 0, restricted_until = NULL WHERE email LIKE ?",
                "%" + DemoCatalog.DOMAIN);
        buildToday(verified, clients, random);
        createRestrictedClient();
    }

    // -------------------------------------------------------------------- Cuentas

    private UUID createAdmin() {
        User admin = new User();
        admin.setEmail("admin" + DemoCatalog.DOMAIN);
        admin.setPasswordHash(passwordEncoder.encode(DemoCatalog.PASSWORD));
        admin.setFullName("Administrador Demo");
        admin.setRole(Role.ADMIN);
        admin.setTermsAcceptedAt(clock.instant());
        return userRepository.save(admin).getId();
    }

    private record ClientAccount(UUID id, String email, boolean organization) {
    }

    private List<ClientAccount> createClients() {
        List<ClientAccount> clients = new ArrayList<>();
        for (int index = 0; index < DemoCatalog.CLIENT_NAMES.size(); index++) {
            String email = index == 0 ? "cliente" + DemoCatalog.DOMAIN : "cliente" + (index + 1) + DemoCatalog.DOMAIN;
            clients.add(new ClientAccount(register(email, DemoCatalog.CLIENT_NAMES.get(index), RegisterRole.CLIENT,
                    ClientType.PERSON, null), email, false));
            pause();
        }
        String orgEmail = "fundacion" + DemoCatalog.DOMAIN;
        clients.add(new ClientAccount(register(orgEmail, "Gloria Suárez", RegisterRole.CLIENT, ClientType.ORGANIZATION,
                "Fundación Mesa Abierta (demo)"), orgEmail, true));
        return clients;
    }

    private void createRestrictedClient() {
        UUID id = register("inasistente" + DemoCatalog.DOMAIN, "Cliente con Restricción", RegisterRole.CLIENT,
                ClientType.PERSON, null);
        for (int index = 0; index < 3; index++) {
            restrictionService.registerNoShow(id); // el admin podrá levantar esta restricción desde su panel
        }
    }

    private record BusinessAccount(UUID ownerId, UUID businessId, DemoBusiness data, boolean verified) {
    }

    private List<BusinessAccount> createBusinesses(UUID adminId) {
        List<BusinessAccount> accounts = new ArrayList<>();
        for (DemoBusiness data : DemoCatalog.BUSINESSES) {
            UUID ownerId = register(data.email(), data.ownerName(), RegisterRole.BUSINESS, null, null);
            BusinessResponse business = businessService.register(ownerId, new BusinessRequest(data.name(),
                    "Negocio ficticio creado para la demostración de RESCATTO.", data.type(), data.address(),
                    data.neighborhood(), data.city(), BigDecimal.valueOf(data.latitude()),
                    BigDecimal.valueOf(data.longitude()), "300 000 0000", "Lun-Sáb 6:00-19:00", data.photo()));
            if (data.verified()) {
                verificationService.verify(business.id(), adminId);
            }
            accounts.add(new BusinessAccount(ownerId, business.id(), data, data.verified()));
            pause();
        }
        return accounts;
    }

    private UUID register(String email, String name, RegisterRole role, ClientType type, String organization) {
        return authService.register(new RegisterRequest(email, DemoCatalog.PASSWORD, name, "300 111 2233", role, type,
                organization, true)).body().user().id();
    }

    // -------------------------------------------------------------------- Historia y presente

    /** Un día de historia: cada negocio publica, hay reservas (recogidas, canceladas y sin recoger) y se corre el reloj. */
    private void buildHistoryDay(int daysAgo, List<BusinessAccount> businesses, List<ClientAccount> clients, Random random) {
        List<UUID> listingIds = new ArrayList<>();
        for (BusinessAccount business : businesses) {
            if (random.nextInt(10) < 2) {
                continue; // no todos los negocios publican todos los días
            }
            Product product = business.data().products().get(random.nextInt(business.data().products().size()));
            int quantity = 4 + random.nextInt(7);
            UUID listingId = publish(business, product, quantity, Duration.ofHours(3), Duration.ofHours(5), false);
            listingIds.add(listingId);

            int reservations = 1 + random.nextInt(3);
            for (int index = 0; index < reservations; index++) {
                ClientAccount client = clients.get(random.nextInt(clients.size() - 1)); // sin la organización
                ClientReservationResponse reservation = tryReserve(client, listingId, 1 + random.nextInt(2));
                if (reservation == null) {
                    continue;
                }
                int fate = random.nextInt(10);
                if (fate < 6) {
                    reservationService.confirmPickup(business.ownerId(), reservation.id(), reservation.pickupCode());
                } else if (fate < 8) {
                    reservationService.cancelMine(client.id(), reservation.id());
                } // el resto queda CONFIRMED y vencerá como "no recogida"
            }
            pause();
        }
        shiftBack(listingIds, daysAgo);
        expirationService.runOnce();
    }

    private void buildToday(List<BusinessAccount> businesses, List<ClientAccount> clients, Random random) {
        ClientAccount camila = clients.get(0);
        ClientAccount organization = clients.get(clients.size() - 1);
        for (int index = 0; index < businesses.size(); index++) {
            BusinessAccount business = businesses.get(index);
            for (Product product : business.data().products()) {
                boolean free = product.price() == 0;
                // Variedad de horarios: algunas por vencer (urgentes), otras en curso y otras para más tarde.
                int shape = (index + product.name().length()) % 3;
                Duration start = shape == 0 ? Duration.ofMinutes(-90) : shape == 1 ? Duration.ofMinutes(-20) : Duration.ofHours(2);
                Duration end = shape == 0 ? Duration.ofMinutes(40) : shape == 1 ? Duration.ofHours(3) : Duration.ofHours(5);
                publish(business, product, 3 + random.nextInt(8), start, end, free);
            }
        }
        // Reservas de hoy: Camila tiene una por recoger (para "Mis reservas") y la fundación otra gratuita.
        BusinessAccount espiga = businesses.get(0);
        UUID later = firstListingOf(espiga, Duration.ofHours(2));
        if (later != null) {
            tryReserve(camila, later, 2);
        }
        BusinessAccount marco = businesses.get(2);
        UUID donation = freeListingOf(marco);
        if (donation != null) {
            tryReserve(organization, donation, 3);
        }
    }

    private UUID publish(BusinessAccount business, Product product, int quantity, Duration start, Duration end, boolean free) {
        Instant now = clock.instant();
        boolean isFree = free || product.price() == 0;
        return listingService.create(business.ownerId(), new ListingRequest(product.name(), product.description(),
                (short) product.categoryId(), product.photo(),
                isFree || product.originalPrice() == 0 ? null : BigDecimal.valueOf(product.originalPrice()),
                isFree ? null : BigDecimal.valueOf(product.price()), isFree, quantity, now.plus(start), now.plus(end),
                "Presenta tu código de reserva en el mostrador.", product.allergens(), true)).id();
    }

    private ClientReservationResponse tryReserve(ClientAccount client, UUID listingId, int quantity) {
        try {
            return reservationService.reserve(client.id(), new ReserveRequest(listingId, quantity));
        } catch (RuntimeException exception) {
            return null; // sin stock, límite de reservas o regla de organizaciones: simplemente se omite
        }
    }

    private UUID firstListingOf(BusinessAccount business, Duration minimumStart) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM food_listing WHERE business_id = ? AND status = 'ACTIVE' "
                + "AND pickup_start > now() + ? * interval '1 minute' ORDER BY created_at LIMIT 1",
                UUID.class, business.businessId(), minimumStart.toMinutes() - 30);
        return ids.isEmpty() ? null : ids.get(0);
    }

    private UUID freeListingOf(BusinessAccount business) {
        List<UUID> ids = jdbc.queryForList("SELECT id FROM food_listing WHERE business_id = ? AND status = 'ACTIVE' "
                + "AND is_free = true ORDER BY created_at DESC LIMIT 1", UUID.class, business.businessId());
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** Corre las fechas de las publicaciones y sus reservas {@code days} días atrás (solo para fabricar historia). */
    private void shiftBack(List<UUID> listingIds, int days) {
        if (listingIds.isEmpty()) {
            return;
        }
        String ids = String.join(",", listingIds.stream().map(id -> "'" + id + "'").toList());
        jdbc.update("UPDATE food_listing SET pickup_start = pickup_start - make_interval(days => ?), "
                + "pickup_deadline = pickup_deadline - make_interval(days => ?), "
                + "created_at = created_at - make_interval(days => ?) WHERE id IN (" + ids + ")", days, days, days);
        jdbc.update("UPDATE reservation SET created_at = created_at - make_interval(days => ?), "
                + "picked_up_at = picked_up_at - make_interval(days => ?), "
                + "cancelled_at = cancelled_at - make_interval(days => ?) WHERE listing_id IN (" + ids + ")", days, days, days);
    }

    // -------------------------------------------------------------------- Estado y limpieza

    private String status() {
        List<String> rows = jdbc.queryForList("SELECT value FROM app_metadata WHERE key = ?", String.class, STATUS_KEY);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void setStatus(String value) {
        jdbc.update("INSERT INTO app_metadata (key, value) VALUES (?, ?) ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value",
                STATUS_KEY, value);
    }

    private boolean demoUsersExist() {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email LIKE ?", Integer.class,
                "%" + DemoCatalog.DOMAIN);
        return count != null && count > 0;
    }

    /** Borra ÚNICAMENTE filas demo (por el dominio de correo), en orden de claves foráneas. */
    void cleanDemoData() {
        String domain = "%" + DemoCatalog.DOMAIN;
        String demoUsers = "(SELECT id FROM app_user WHERE email LIKE ?)";
        String demoListings = "(SELECT l.id FROM food_listing l JOIN business b ON b.id = l.business_id "
                + "WHERE b.owner_id IN " + demoUsers + ")";
        jdbc.update("DELETE FROM notification WHERE user_id IN " + demoUsers, domain);
        jdbc.update("DELETE FROM reservation WHERE client_id IN " + demoUsers + " OR listing_id IN " + demoListings, domain, domain);
        jdbc.update("DELETE FROM food_listing WHERE id IN " + demoListings, domain);
        jdbc.update("UPDATE business SET verified_by = NULL WHERE owner_id IN " + demoUsers, domain);
        jdbc.update("DELETE FROM business WHERE owner_id IN " + demoUsers, domain);
        jdbc.update("DELETE FROM restriction_lift_log WHERE user_id IN " + demoUsers + " OR lifted_by IN " + demoUsers, domain, domain);
        jdbc.update("DELETE FROM refresh_token WHERE user_id IN " + demoUsers, domain);
        jdbc.update("DELETE FROM app_user WHERE email LIKE ?", domain);
    }

    private static void pause() {
        try {
            Thread.sleep(THROTTLE_MILLIS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
