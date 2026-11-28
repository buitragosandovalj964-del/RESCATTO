package com.rescatto.business;

import com.rescatto.common.error.ApiException;
import com.rescatto.user.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso del dueño sobre SU negocio. El dueño siempre sale del token, nunca de la petición. */
@Service
@RequiredArgsConstructor
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;

    @Transactional
    public BusinessResponse register(UUID ownerId, BusinessRequest request) {
        if (businessRepository.existsByOwnerId(ownerId)) {
            throw ApiException.conflict("Ya registraste un negocio. Puedes editarlo desde tu panel.");
        }
        Business business = new Business();
        business.setOwner(userRepository.getReferenceById(ownerId));
        copyEditableFields(request, business);
        try {
            businessRepository.saveAndFlush(business);
        } catch (DataIntegrityViolationException exception) {
            // Dos registros simultáneos del mismo dueño: gana la restricción UNIQUE(owner_id).
            throw ApiException.conflict("Ya registraste un negocio. Puedes editarlo desde tu panel.");
        }
        return BusinessResponse.from(business);
    }

    @Transactional(readOnly = true)
    public BusinessResponse getMine(UUID ownerId) {
        return BusinessResponse.from(findMine(ownerId));
    }

    /**
     * Edita el negocio. Un negocio suspendido no puede editarse; uno rechazado vuelve a PENDING
     * al corregirlo (queda de nuevo en la cola del admin).
     */
    @Transactional
    public BusinessResponse updateMine(UUID ownerId, BusinessRequest request) {
        Business business = businessRepository.findByOwnerIdForUpdate(ownerId)
                .orElseThrow(() -> ApiException.notFound("Aún no has registrado tu negocio."));
        if (business.getVerificationStatus() == VerificationStatus.SUSPENDED) {
            throw ApiException.forbidden("Tu negocio está suspendido. Contacta a soporte.");
        }
        copyEditableFields(request, business);
        if (business.getVerificationStatus() == VerificationStatus.REJECTED) {
            business.setVerificationStatus(VerificationStatus.PENDING);
            business.setStatusReason(null);
        }
        return BusinessResponse.from(business);
    }

    private Business findMine(UUID ownerId) {
        return businessRepository.findByOwnerId(ownerId)
                .orElseThrow(() -> ApiException.notFound("Aún no has registrado tu negocio."));
    }

    private void copyEditableFields(BusinessRequest request, Business business) {
        business.setName(request.name().trim());
        business.setDescription(blankToNull(request.description()));
        business.setBusinessType(request.businessType());
        business.setAddress(request.address().trim());
        business.setNeighborhood(blankToNull(request.neighborhood()));
        business.setCity(request.city().trim());
        business.setLatitude(request.latitude());
        business.setLongitude(request.longitude());
        business.setPhone(blankToNull(request.phone()));
        business.setOpeningHours(blankToNull(request.openingHours()));
        business.setImageUrl(blankToNull(request.imageUrl()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
