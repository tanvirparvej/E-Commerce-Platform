package com.ecommerce.user.domain.repository;

import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.model.Address;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * CQRS read-side projection repository for customer addresses.
 */
public interface AddressReadRepository extends Repository<Address, UUID> {

    @Query("""
            SELECT new com.ecommerce.user.api.dto.AddressResponse(
                a.id, a.userId, a.label, a.recipientName, a.line1, a.line2,
                a.city, a.state, a.postalCode, a.country, a.isDefault, a.createdAt
            )
            FROM Address a
            WHERE a.userId = :userId
            ORDER BY a.isDefault DESC, a.createdAt ASC
            """)
    List<AddressResponse> findAllByUserIdOrderByDefaultAndCreatedAt(@Param("userId") UUID userId);

    @Query("""
            SELECT new com.ecommerce.user.api.dto.AddressResponse(
                a.id, a.userId, a.label, a.recipientName, a.line1, a.line2,
                a.city, a.state, a.postalCode, a.country, a.isDefault, a.createdAt
            )
            FROM Address a
            WHERE a.id = :addressId
            """)
    Optional<AddressResponse> findAddressById(@Param("addressId") UUID addressId);
}
