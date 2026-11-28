package com.rescatto.listing;

import com.rescatto.business.Business;
import com.rescatto.business.BusinessRepository;
import com.rescatto.business.VerificationStatus;
import com.rescatto.category.FoodCategory;
import com.rescatto.category.FoodCategoryRepository;
import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de publicaciones. El negocio sale SIEMPRE del token: una publicación ajena responde 404.
 * Las operaciones que cambian una publicación la bloquean (FOR UPDATE) para serializarlas.
 */
@Service
@RequiredArgsConstructor
public class ListingService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final String LISTING_NOT_FOUND = "Publicación no encontrada.";
    /** Estados en los que aún se puede editar una publicación. */
    private static final Set<ListingStatus> EDITABLE_STATUSES =
            EnumSet.of(ListingStatus.DRAFT, ListingStatus.ACTIVE, ListingStatus.SOLD_OUT);

    private final FoodListingRepository listingRepository;
    private final BusinessRepository businessRepository;
    private final FoodCategoryRepository categoryRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional
    public ListingResponse create(UUID ownerId, ListingRequest request) {
        Business business = requireVerifiedBusiness(ownerId);
        Instant now = clock.instant();
        Instant pickupStart = normalize(request.pickupStart());
        Instant pickupDeadline = normalize(request.pickupDeadline());
        ListingRules.validatePickupWindow(pickupStart, pickupDeadline, now);
        BigDecimal rescuePrice = ListingRules.resolveRescuePrice(request.free(), request.rescuePrice(),
                request.originalPrice());

        FoodListing listing = new FoodListing();
        listing.setBusiness(business);
        copyEditableFields(request, listing, rescuePrice, pickupStart, pickupDeadline);
        listing.setTotalQuantity(request.quantity());
        listing.setAvailableQuantity(request.quantity());

        if (Boolean.TRUE.equals(request.publishNow())) {
            ListingRules.validateEnoughTimeToPublish(listing.getPickupDeadline(), now);
            listing.setStatus(ListingStatus.ACTIVE);
        }
        listingRepository.saveAndFlush(listing);
        return ListingResponse.from(listing);
    }

    @Transactional(readOnly = true)
    public ListingResponse getMine(UUID ownerId, UUID listingId) {
        return ListingResponse.from(listingRepository.findOwned(listingId, ownerId)
                .orElseThrow(() -> ApiException.notFound(LISTING_NOT_FOUND)));
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingResponse> listMine(UUID ownerId, ListingStatus status, int page, int size) {
        Business business = findBusiness(ownerId);
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<FoodListing> result = status == null
                ? listingRepository.findByBusiness(business.getId(), pageRequest)
                : listingRepository.findByBusinessAndStatus(business.getId(), status, pageRequest);
        return PageResponse.from(result.map(ListingResponse::from));
    }

    /**
     * Edita una publicación. Con unidades ya reservadas se protege a los clientes: no se puede
     * bajar la cantidad por debajo de lo reservado, ni cambiar entre gratis/pago, ni mover el inicio
     * de la recogida, ni acortar la fecha límite.
     */
    @Transactional
    public ListingResponse update(UUID ownerId, UUID listingId, ListingRequest request) {
        requireVerifiedBusiness(ownerId);
        FoodListing listing = lockOwned(listingId, ownerId);
        if (!EDITABLE_STATUSES.contains(listing.getStatus())) {
            throw ApiException.conflict("Una publicación " + listing.getStatus() + " ya no se puede editar.");
        }
        Instant now = clock.instant();
        Instant pickupStart = normalize(request.pickupStart());
        Instant pickupDeadline = normalize(request.pickupDeadline());
        ListingRules.validatePickupWindow(pickupStart, pickupDeadline, now);
        BigDecimal rescuePrice = ListingRules.resolveRescuePrice(request.free(), request.rescuePrice(),
                request.originalPrice());

        int reserved = listing.reservedQuantity();
        if (reserved > 0) {
            guardAgainstChangesThatHurtReservations(listing, request, reserved, pickupStart, pickupDeadline);
        }

        copyEditableFields(request, listing, rescuePrice, pickupStart, pickupDeadline);
        listing.setTotalQuantity(request.quantity());
        listing.setAvailableQuantity(request.quantity() - reserved);
        syncStatusWithQuantity(listing);
        return ListingResponse.from(listing);
    }

    @Transactional
    public ListingResponse publish(UUID ownerId, UUID listingId) {
        requireVerifiedBusiness(ownerId);
        FoodListing listing = lockOwned(listingId, ownerId);
        requireTransition(listing, ListingStatus.ACTIVE, "Solo se puede publicar un borrador.");
        ListingRules.validatePickupWindow(listing.getPickupStart(), listing.getPickupDeadline(), clock.instant());
        ListingRules.validateEnoughTimeToPublish(listing.getPickupDeadline(), clock.instant());
        listing.setStatus(ListingStatus.ACTIVE);
        return ListingResponse.from(listing);
    }

    /** Pausa (ACTIVE -> DRAFT): solo si nadie ha reservado, para no dejar a un cliente con una reserva huérfana. */
    @Transactional
    public ListingResponse pause(UUID ownerId, UUID listingId) {
        findBusiness(ownerId);
        FoodListing listing = lockOwned(listingId, ownerId);
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw ApiException.conflict("Solo se puede pausar una publicación activa.");
        }
        if (listing.reservedQuantity() > 0) {
            throw ApiException.conflict(
                    "No puedes pausar una publicación con unidades reservadas. Cancélala o espera a que termine.");
        }
        listing.setStatus(ListingStatus.DRAFT);
        return ListingResponse.from(listing);
    }

    @Transactional
    public ListingResponse cancelByOwner(UUID ownerId, UUID listingId, String reason) {
        findBusiness(ownerId);
        return cancel(lockOwned(listingId, ownerId), reason, false);
    }

    /** Moderación: el admin cancela cualquier publicación. */
    @Transactional
    public ListingResponse cancelByAdmin(UUID listingId, String reason) {
        FoodListing listing = listingRepository.findByIdForUpdate(listingId)
                .orElseThrow(() -> ApiException.notFound(LISTING_NOT_FOUND));
        return cancel(listing, reason, true);
    }

    private ListingResponse cancel(FoodListing listing, String reason, boolean byAdmin) {
        requireTransition(listing, ListingStatus.CANCELLED, "La publicación ya está finalizada.");
        listing.setStatus(ListingStatus.CANCELLED);
        listing.setCancelReason(reason == null || reason.isBlank() ? null : reason.trim());
        eventPublisher.publishEvent(new ListingCancelledEvent(
                listing.getId(), listing.getBusiness().getId(), listing.getCancelReason(), byAdmin));
        return ListingResponse.from(listing);
    }

    // ---------- Apoyos privados ----------

    private void guardAgainstChangesThatHurtReservations(FoodListing listing, ListingRequest request, int reserved,
            Instant pickupStart, Instant pickupDeadline) {
        if (request.quantity() < reserved) {
            throw ApiException.conflict("Ya hay " + reserved + " unidades reservadas: la cantidad no puede ser menor.");
        }
        if (request.free() != listing.isFree()) {
            throw ApiException.conflict("Con unidades reservadas no puedes cambiar entre gratuita y de pago.");
        }
        if (!pickupStart.equals(listing.getPickupStart())) {
            throw ApiException.conflict("Con unidades reservadas no puedes cambiar el inicio de la recogida.");
        }
        if (pickupDeadline.isBefore(listing.getPickupDeadline())) {
            throw ApiException.conflict("Con unidades reservadas solo puedes ampliar la fecha límite, no acortarla.");
        }
    }

    /** ACTIVE <-> SOLD_OUT según la cantidad disponible. */
    private void syncStatusWithQuantity(FoodListing listing) {
        if (listing.getStatus() == ListingStatus.ACTIVE && listing.getAvailableQuantity() == 0) {
            listing.setStatus(ListingStatus.SOLD_OUT);
        } else if (listing.getStatus() == ListingStatus.SOLD_OUT && listing.getAvailableQuantity() > 0) {
            listing.setStatus(ListingStatus.ACTIVE);
        }
    }

    private void requireTransition(FoodListing listing, ListingStatus target, String message) {
        if (!listing.getStatus().canTransitionTo(target)) {
            throw ApiException.conflict(message + " (estado actual: " + listing.getStatus() + ")");
        }
    }

    /** Comprueba que es del dueño (si no, 404) y luego bloquea la fila para modificarla. */
    private FoodListing lockOwned(UUID listingId, UUID ownerId) {
        if (!listingRepository.existsOwnedBy(listingId, ownerId)) {
            throw ApiException.notFound(LISTING_NOT_FOUND);
        }
        return listingRepository.findByIdForUpdate(listingId)
                .orElseThrow(() -> ApiException.notFound(LISTING_NOT_FOUND));
    }

    private Business findBusiness(UUID ownerId) {
        return businessRepository.findByOwnerId(ownerId)
                .orElseThrow(() -> ApiException.notFound("Primero registra tu negocio."));
    }

    private Business requireVerifiedBusiness(UUID ownerId) {
        Business business = findBusiness(ownerId);
        if (business.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw ApiException.forbidden("Tu negocio debe estar verificado para publicar (estado actual: "
                    + business.getVerificationStatus() + ").");
        }
        return business;
    }

    private void copyEditableFields(ListingRequest request, FoodListing listing, BigDecimal rescuePrice,
            Instant pickupStart, Instant pickupDeadline) {
        FoodCategory category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> ApiException.badRequest("La categoría no existe."));
        listing.setCategory(category);
        listing.setName(request.name().trim());
        listing.setDescription(blankToNull(request.description()));
        listing.setImageUrl(blankToNull(request.imageUrl()));
        listing.setOriginalPrice(request.originalPrice());
        listing.setRescuePrice(rescuePrice);
        listing.setFree(request.free());
        listing.setPickupStart(pickupStart);
        listing.setPickupDeadline(pickupDeadline);
        listing.setPickupConditions(blankToNull(request.pickupConditions()));
        listing.setAllergens(blankToNull(request.allergens()));
    }

    /**
     * Los horarios se guardan SIEMPRE a precisión de segundos. Así lo almacenado es idéntico al valor
     * normalizado de cualquier petición, y no hay diferencias de microsegundos entre lo que envía el
     * cliente y lo que redondea PostgreSQL (causa raíz de una comparación intermitente).
     */
    private static Instant normalize(Instant instant) {
        return instant.truncatedTo(ChronoUnit.SECONDS);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
