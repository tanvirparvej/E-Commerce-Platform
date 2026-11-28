package com.ecommerce.user.application.query;

import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.domain.repository.AddressReadRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CQRS read-side handler listing a customer's addresses ordered by default first, then creation time.
 */
@Service
public class ListMyAddressesQueryHandler {

    private final AddressReadRepository addressReadRepository;

    public ListMyAddressesQueryHandler(AddressReadRepository addressReadRepository) {
        this.addressReadRepository = addressReadRepository;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> handle(ListMyAddressesQuery query) {
        return addressReadRepository.findAllByUserIdOrderByDefaultAndCreatedAt(query.userId());
    }
}
