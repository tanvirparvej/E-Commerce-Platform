package com.ecommerce.user.application.command;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.model.Address;
import com.ecommerce.user.domain.repository.AddressWriteRepository;
import com.ecommerce.user.domain.repository.UserProfileWriteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressCommandHandlersTest {

    @Mock
    private AddressWriteRepository addressWriteRepository;

    @Mock
    private UserProfileWriteRepository userProfileWriteRepository;

    @InjectMocks
    private AddAddressCommandHandler addAddressHandler;

    @InjectMocks
    private UpdateAddressCommandHandler updateAddressHandler;

    @InjectMocks
    private DeleteAddressCommandHandler deleteAddressHandler;

    @Test
    void addDefaultAddressClearsExistingDefaultBeforeSaving() {
        UUID userId = UUID.randomUUID();
        when(userProfileWriteRepository.existsById(userId)).thenReturn(true);
        when(addressWriteRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressResponse response = addAddressHandler.handle(new AddAddressCommand(
                userId, "Home", "Jane Doe", "123 Main St", "Apt 4B",
                "Austin", "TX", "78701", "US", true
        ));

        InOrder order = inOrder(addressWriteRepository);
        order.verify(addressWriteRepository).clearDefaultForUser(userId);
        order.verify(addressWriteRepository).save(any(Address.class));

        assertThat(response.userId()).isEqualTo(userId);
        assertThat(response.label()).isEqualTo("Home");
        assertThat(response.isDefault()).isTrue();
    }

    @Test
    void addNonDefaultAddressDoesNotClearExistingDefault() {
        UUID userId = UUID.randomUUID();
        when(userProfileWriteRepository.existsById(userId)).thenReturn(true);
        when(addressWriteRepository.save(any(Address.class))).thenAnswer(inv -> inv.getArgument(0));

        AddressResponse response = addAddressHandler.handle(new AddAddressCommand(
                userId, "Work", "Jane Doe", "456 Office Blvd", null,
                "Austin", "TX", "78702", "US", false
        ));

        verify(addressWriteRepository, never()).clearDefaultForUser(any());
        verify(addressWriteRepository).save(any(Address.class));
        assertThat(response.isDefault()).isFalse();
    }

    @Test
    void addAddressThrowsNotFoundWhenProfileMissing() {
        UUID userId = UUID.randomUUID();
        when(userProfileWriteRepository.existsById(userId)).thenReturn(false);

        assertThatThrownBy(() -> addAddressHandler.handle(new AddAddressCommand(
                userId, "Home", "Jane Doe", "123 Main St", null,
                "Austin", "TX", "78701", "US", true
        )))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(addressWriteRepository, never()).clearDefaultForUser(any());
        verify(addressWriteRepository, never()).save(any());
    }

    @Test
    void updateAddressToDefaultClearsOtherDefaultsAndUpdatesFields() {
        UUID userId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Address existing = new Address(
                addressId, userId, "Old", "Jane Doe", "100 Old St", null,
                "Dallas", "TX", "75001", "US", false
        );
        when(addressWriteRepository.findById(addressId)).thenReturn(Optional.of(existing));
        when(addressWriteRepository.save(existing)).thenReturn(existing);

        AddressResponse response = updateAddressHandler.handle(new UpdateAddressCommand(
                userId, addressId, "Home", "Jane Doe", "200 New St", "Suite 1",
                "Austin", "TX", "78701", "US", true
        ));

        InOrder order = inOrder(addressWriteRepository);
        order.verify(addressWriteRepository).clearDefaultForUserExcluding(userId, addressId);
        order.verify(addressWriteRepository).save(existing);

        assertThat(response.label()).isEqualTo("Home");
        assertThat(response.line1()).isEqualTo("200 New St");
        assertThat(response.isDefault()).isTrue();
    }

    @Test
    void updateAddressRejectsNonOwnerWithForbidden() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Address existing = new Address(
                addressId, ownerId, "Home", "Owner", "100 Main St", null,
                "Austin", "TX", "78701", "US", true
        );
        when(addressWriteRepository.findById(addressId)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> updateAddressHandler.handle(new UpdateAddressCommand(
                otherUserId, addressId, "Hijack", "Other", "999 Bad St", null,
                "Austin", "TX", "78701", "US", true
        )))
                .isInstanceOf(ForbiddenException.class);

        verify(addressWriteRepository, never()).clearDefaultForUserExcluding(any(), any());
        verify(addressWriteRepository, never()).save(any());
    }

    @Test
    void updateAddressThrowsNotFoundWhenMissing() {
        UUID userId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(addressWriteRepository.findById(addressId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> updateAddressHandler.handle(new UpdateAddressCommand(
                userId, addressId, "Home", "Jane", "100 Main St", null,
                "Austin", "TX", "78701", "US", false
        )))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteAddressDeletesWhenOwnedAndRejectsNonOwnerOrMissing() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Address existing = new Address(
                addressId, ownerId, "Home", "Owner", "100 Main St", null,
                "Austin", "TX", "78701", "US", false
        );

        when(addressWriteRepository.findById(addressId)).thenReturn(Optional.of(existing));
        deleteAddressHandler.handle(new DeleteAddressCommand(ownerId, addressId));
        verify(addressWriteRepository).delete(existing);

        assertThatThrownBy(() -> deleteAddressHandler.handle(new DeleteAddressCommand(otherUserId, addressId)))
                .isInstanceOf(ForbiddenException.class);

        UUID missingId = UUID.randomUUID();
        when(addressWriteRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> deleteAddressHandler.handle(new DeleteAddressCommand(ownerId, missingId)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
