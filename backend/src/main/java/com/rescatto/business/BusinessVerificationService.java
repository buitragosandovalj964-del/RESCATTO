package com.rescatto.business;

import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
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
        return AdminBusinessResponse.from(business);
    }
}
