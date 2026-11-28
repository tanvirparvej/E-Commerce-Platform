package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.model.Address;
import com.ecommerce.user.domain.repository.AddressWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles updating an existing address with ownership validation and {@code isDefault} exclusivity.
 */
@Service
public class UpdateAddressCommandHandler {

    private final AddressWriteRepository addressWriteRepository;

    public UpdateAddressCommandHandler(AddressWriteRepository addressWriteRepository) {
        this.addressWriteRepository = addressWriteRepository;
    }

    @Transactional
    public AddressResponse handle(UpdateAddressCommand command) {
        Address address = addressWriteRepository.findById(command.addressId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ADDRESS_NOT_FOUND",
                        "Address not found: " + command.addressId()
                ));

        if (!address.getUserId().equals(command.userId())) {
            throw new ForbiddenException(
                    "ADDRESS_OWNERSHIP_DENIED",
                    "Address " + command.addressId() + " does not belong to user " + command.userId()
            );
        }

        if (command.isDefault()) {
            addressWriteRepository.clearDefaultForUserExcluding(command.userId(), address.getId());
        }

        address.updateDetails(
                command.label(),
                command.recipientName(),
                command.line1(),
                command.line2(),
                command.city(),
                command.state(),
                command.postalCode(),
                command.country(),
                command.isDefault()
        );

        Address saved = addressWriteRepository.save(address);
        return AddressResponse.from(saved);
    }
}
