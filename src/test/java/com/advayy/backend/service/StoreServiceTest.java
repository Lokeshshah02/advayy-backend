package com.advayy.backend.service;

import com.advayy.backend.dto.request.StoreRequest;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.StoreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @InjectMocks
    private StoreService storeService;

    @Test
    void createsMultipleStoresForTheSameManager() {
        StoreRequest request = new StoreRequest();
        request.setName("Market");
        request.setLine1("1 Main Street");
        request.setCity("Bengaluru");
        request.setState("Karnataka");
        request.setPincode("560001");
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);
        request.setDeliveryRadius(5.0);
        when(storeRepository.save(any(Store.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Store first = storeService.createStore(request, "manager-1");
        Store second = storeService.createStore(request, "manager-1");

        assertNotNull(first);
        assertNotNull(second);
        verify(storeRepository, times(2)).save(any(Store.class));
    }
}
