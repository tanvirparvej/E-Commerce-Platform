package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.domain.model.Address;
import com.ecommerce.user.domain.repository.AddressWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles deleting an address after verifying ownership.
 */
@Service
public class DeleteAddressCommandHandler {

    private final AddressWriteRepository addressWriteRepository;

    public DeleteAddressCommandHandler(AddressWriteRepository addressWriteRepository) {
        this.addressWriteRepository = addressWriteRepository;
    }

    @Transactional
    public void handle(DeleteAddressCommand command) {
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

        addressWriteRepository.delete(address);
    }
}
