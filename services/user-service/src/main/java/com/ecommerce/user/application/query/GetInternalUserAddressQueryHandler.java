package com.ecommerce.user.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.repository.AddressReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CQRS read-side handler fetching an address and verifying ownership for internal service calls.
 */
@Service
public class GetInternalUserAddressQueryHandler {

    private final AddressReadRepository addressReadRepository;

    public GetInternalUserAddressQueryHandler(AddressReadRepository addressReadRepository) {
        this.addressReadRepository = addressReadRepository;
    }

    @Transactional(readOnly = true)
    public AddressResponse handle(GetInternalUserAddressQuery query) {
        AddressResponse address = addressReadRepository.findAddressById(query.addressId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ADDRESS_NOT_FOUND",
                        "Address not found: " + query.addressId()
                ));

        if (!address.userId().equals(query.userId())) {
            throw new ForbiddenException(
                    "ADDRESS_OWNERSHIP_DENIED",
                    "Address " + query.addressId() + " does not belong to user " + query.userId()
            );
        }

        return address;
    }
}
