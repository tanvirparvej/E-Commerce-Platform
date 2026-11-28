package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.model.Address;
import com.ecommerce.user.domain.repository.AddressWriteRepository;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Handles adding a new address to a customer's address book while maintaining {@code isDefault} exclusivity.
 */
@Service
public class AddAddressCommandHandler {

    private final AddressWriteRepository addressWriteRepository;
    private final UserProfileWriteRepository userProfileWriteRepository;

    public AddAddressCommandHandler(
            AddressWriteRepository addressWriteRepository,
            UserProfileWriteRepository userProfileWriteRepository
    ) {
        this.addressWriteRepository = addressWriteRepository;
        this.userProfileWriteRepository = userProfileWriteRepository;
    }

    @Transactional
    public AddressResponse handle(AddAddressCommand command) {
        if (!userProfileWriteRepository.existsById(command.userId())) {
            throw new ResourceNotFoundException(
                    "USER_PROFILE_NOT_FOUND",
                    "User profile not found for userId: " + command.userId()
            );
        }

        if (command.isDefault()) {
            addressWriteRepository.clearDefaultForUser(command.userId());
        }

        Address address = new Address(
                UUID.randomUUID(),
                command.userId(),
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
