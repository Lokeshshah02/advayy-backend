package com.advayy.backend.service;

import com.advayy.backend.repository.NotificationRepository;
import com.corundumstudio.socketio.BroadcastOperations;
import com.corundumstudio.socketio.SocketIOServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationAndSocketTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Mock
    private SocketIOServer socketIOServer;

    @InjectMocks
    private SocketIOService socketIOService;

    @Test
    void returnsUnreadNotificationCountForUser() {
        when(notificationRepository.countByUserIdAndIsReadFalse("user-1")).thenReturn(4L);

        long count = notificationService.getUnreadCount("user-1");

        assertEquals(4L, count);
        verify(notificationRepository).countByUserIdAndIsReadFalse("user-1");
    }

    @Test
    void broadcastsOrderStatusWithoutSimulationByDefault() {
        BroadcastOperations ops = mock(BroadcastOperations.class);
        when(socketIOServer.getRoomOperations("order:ord-1")).thenReturn(ops);

        socketIOService.broadcastOrderStatusUpdate("ord-1", "OUT_FOR_DELIVERY");

        verify(socketIOServer).getRoomOperations("order:ord-1");
    }
}
