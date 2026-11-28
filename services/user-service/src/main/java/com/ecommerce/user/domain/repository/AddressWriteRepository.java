package com.ecommerce.user.domain.repository;

import com.ecommerce.user.domain.model.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/**
 * CQRS write-side JPA repository for {@link Address} entities.
 */
public interface AddressWriteRepository extends JpaRepository<Address, UUID> {

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Address a SET a.isDefault = false WHERE a.userId = :userId AND a.isDefault = true")
    void clearDefaultForUser(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Address a SET a.isDefault = false WHERE a.userId = :userId AND a.id <> :addressId AND a.isDefault = true")
    void clearDefaultForUserExcluding(@Param("userId") UUID userId, @Param("addressId") UUID addressId);
}
