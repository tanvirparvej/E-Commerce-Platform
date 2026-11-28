package com.ecommerce.user.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.domain.repository.AddressReadRepository;
import com.ecommerce.user.domain.repository.UserProfileReadRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserQueryHandlersTest {

    @Mock
    private UserProfileReadRepository userProfileReadRepository;

    @Mock
    private AddressReadRepository addressReadRepository;

    @InjectMocks
    private GetMyProfileQueryHandler getMyProfileQueryHandler;

    @InjectMocks
    private ListMyAddressesQueryHandler listMyAddressesQueryHandler;

    @InjectMocks
    private GetInternalUserAddressQueryHandler getInternalUserAddressQueryHandler;

    @Test
    void getMyProfileReturnsProfileOrThrowsNotFound() {
        UUID userId = UUID.randomUUID();
        UserProfileResponse profile = new UserProfileResponse(
                userId, "jane@example.com", "Jane", "Doe", "555-0100", null, Instant.now(), Instant.now()
        );
        when(userProfileReadRepository.findProfileByUserId(userId)).thenReturn(Optional.of(profile));

        assertThat(getMyProfileQueryHandler.handle(new GetMyProfileQuery(userId))).isEqualTo(profile);

        UUID missingId = UUID.randomUUID();
        when(userProfileReadRepository.findProfileByUserId(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> getMyProfileQueryHandler.handle(new GetMyProfileQuery(missingId)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listMyAddressesReturnsOrderedAddressesForUser() {
        UUID userId = UUID.randomUUID();
        AddressResponse defaultAddr = new AddressResponse(
                UUID.randomUUID(), userId, "Home", "Jane", "1 Main St", null,
                "Austin", "TX", "78701", "US", true, Instant.now()
        );
        AddressResponse secondaryAddr = new AddressResponse(
                UUID.randomUUID(), userId, "Work", "Jane", "2 Office Rd", null,
                "Austin", "TX", "78702", "US", false, Instant.now()
        );
        when(addressReadRepository.findAllByUserIdOrderByDefaultAndCreatedAt(userId))
                .thenReturn(List.of(defaultAddr, secondaryAddr));

        List<AddressResponse> result = listMyAddressesQueryHandler.handle(new ListMyAddressesQuery(userId));

        assertThat(result).containsExactly(defaultAddr, secondaryAddr);
    }

    @Test
    void getInternalUserAddressValidatesOwnershipAndExistence() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        AddressResponse address = new AddressResponse(
                addressId, ownerId, "Home", "Jane", "1 Main St", null,
                "Austin", "TX", "78701", "US", true, Instant.now()
        );
        when(addressReadRepository.findAddressById(addressId)).thenReturn(Optional.of(address));

        assertThat(getInternalUserAddressQueryHandler.handle(new GetInternalUserAddressQuery(ownerId, addressId)))
                .isEqualTo(address);

        assertThatThrownBy(() -> getInternalUserAddressQueryHandler.handle(
                new GetInternalUserAddressQuery(otherUserId, addressId)))
                .isInstanceOf(ForbiddenException.class);

        UUID missingAddressId = UUID.randomUUID();
        when(addressReadRepository.findAddressById(missingAddressId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> getInternalUserAddressQueryHandler.handle(
                new GetInternalUserAddressQuery(ownerId, missingAddressId)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
