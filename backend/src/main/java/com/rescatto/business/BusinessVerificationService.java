package com.rescatto.business;

import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
import com.rescatto.notification.NotificationService;
import com.rescatto.notification.NotificationType;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Verificación manual de negocios por el admin (flujo sin integraciones costosas). */
@Service
@RequiredArgsConstructor
public class BusinessVerificationService {

    private static final int MAX_PAGE_SIZE = 50;

    private final BusinessRepository businessRepository;
    private final Clock clock;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public PageResponse<AdminBusinessResponse> list(VerificationStatus status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Business> result = status == null
                ? businessRepository.findAllWithOwner(pageRequest)
                : businessRepository.findByStatusWithOwner(status, pageRequest);
        return PageResponse.from(result.map(AdminBusinessResponse::from));
    }

    @Transactional(readOnly = true)
    public AdminBusinessResponse get(UUID businessId) {
        return AdminBusinessResponse.from(businessRepository.findWithOwnerById(businessId)
                .orElseThrow(() -> ApiException.notFound("Negocio no encontrado.")));
    }

    @Transactional
    public AdminBusinessResponse verify(UUID businessId, UUID adminId) {
        return changeStatus(businessId, adminId, VerificationStatus.PENDING, VerificationStatus.VERIFIED, null);
    }

    @Transactional
    public AdminBusinessResponse reject(UUID businessId, UUID adminId, String reason) {
        return changeStatus(businessId, adminId, VerificationStatus.PENDING, VerificationStatus.REJECTED, reason);
    }

    @Transactional
    public AdminBusinessResponse suspend(UUID businessId, UUID adminId, String reason) {
        return changeStatus(businessId, adminId, VerificationStatus.VERIFIED, VerificationStatus.SUSPENDED, reason);
    }

    /** Un negocio suspendido vuelve a VERIFIED sin repetir la verificación. */
    @Transactional
    public AdminBusinessResponse reactivate(UUID businessId, UUID adminId) {
        return changeStatus(businessId, adminId, VerificationStatus.SUSPENDED, VerificationStatus.VERIFIED, null);
    }

    /**
     * Único punto donde cambia el estado. Bloquea la fila: si dos admins actúan a la vez,
     * el segundo ve el estado ya cambiado y recibe 409 en vez de pisar al primero.
     * Cada acción exige su estado de origen: así "reactivar" no sirve para saltarse la verificación
     * ni "verificar" para levantar una suspensión.
     */
    private AdminBusinessResponse changeStatus(UUID businessId, UUID adminId, VerificationStatus expectedCurrent,
            VerificationStatus target, String reason) {
        Business business = businessRepository.findByIdForUpdate(businessId)
                .orElseThrow(() -> ApiException.notFound("Negocio no encontrado."));
        VerificationStatus current = business.getVerificationStatus();
        if (current != expectedCurrent || !current.canTransitionTo(target)) {
            throw ApiException.conflict("No se puede pasar un negocio de " + current + " a " + target + ".");
        }

        business.setVerificationStatus(target);
        business.setStatusReason(reason == null ? null : reason.trim());
        if (target == VerificationStatus.VERIFIED) {
            business.setVerifiedAt(clock.instant());
            business.setVerifiedBy(adminId);
        }
        notifyOwner(business, expectedCurrent, target, reason);
        return AdminBusinessResponse.from(business);
    }

    /** Avisa al dueño del resultado, con el motivo cuando lo hay. */
    private void notifyOwner(Business business, VerificationStatus previous, VerificationStatus target, String reason) {
        NotificationType type;
        String title;
        String message;
        if (target == VerificationStatus.VERIFIED && previous == VerificationStatus.SUSPENDED) {
            type = NotificationType.BUSINESS_REACTIVATED;
            title = "Tu negocio fue reactivado";
            message = "«" + business.getName() + "» volvió a estar verificado y puede publicar.";
        } else if (target == VerificationStatus.VERIFIED) {
            type = NotificationType.BUSINESS_VERIFIED;
            title = "¡Tu negocio fue verificado!";
            message = "«" + business.getName() + "» ya puede publicar excedentes.";
        } else if (target == VerificationStatus.REJECTED) {
            type = NotificationType.BUSINESS_REJECTED;
            title = "Tu negocio necesita correcciones";
            message = "No pudimos verificar «" + business.getName() + "». Motivo: " + reason
                    + ". Corrige los datos y vuelve a enviarlo.";
        } else {
            type = NotificationType.BUSINESS_SUSPENDED;
            title = "Tu negocio fue suspendido";
            message = "«" + business.getName() + "» fue suspendido. Motivo: " + reason + ".";
        }
        notifications.send(business.getOwner().getId(), type, title, message, null, null);
    }
}
