package com.ecommerce.shipping.application.query;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.domain.exception.ShipmentNotFoundException;
import com.ecommerce.shipping.domain.model.Shipment;
import com.ecommerce.shipping.domain.model.ShipmentStatus;
import com.ecommerce.shipping.domain.repository.ShipmentReadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetShipmentByOrderQueryHandlerTest {

    @Mock
    private ShipmentReadRepository shipmentReadRepository;

    private GetShipmentByOrderQueryHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GetShipmentByOrderQueryHandler(shipmentReadRepository);
    }

    @Test
    void ownerAndAdminCanViewShipmentWhileOtherUsersAreForbidden() {
        UUID orderId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        Shipment shipment = Shipment.create(orderId, ownerId, "FASTSHIP", "TRK-READ01", "{\"city\":\"Boston\"}", null, null);
        when(shipmentReadRepository.findWithEventsByOrderId(orderId)).thenReturn(Optional.of(shipment));

        ShipmentResponse ownerView = handler.handle(new GetShipmentByOrderQuery(orderId, ownerId, false));
        assertThat(ownerView.trackingNumber()).isEqualTo("TRK-READ01");
        assertThat(ownerView.status()).isEqualTo(ShipmentStatus.LABEL_CREATED);

        ShipmentResponse adminView = handler.handle(new GetShipmentByOrderQuery(orderId, strangerId, true));
        assertThat(adminView.orderId()).isEqualTo(orderId);

        assertThatThrownBy(() -> handler.handle(new GetShipmentByOrderQuery(orderId, strangerId, false)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void throwsNotFoundWhenOrderHasNoShipment() {
        UUID orderId = UUID.randomUUID();
        when(shipmentReadRepository.findWithEventsByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new GetShipmentByOrderQuery(orderId, UUID.randomUUID(), false)))
                .isInstanceOf(ShipmentNotFoundException.class);
    }
}
