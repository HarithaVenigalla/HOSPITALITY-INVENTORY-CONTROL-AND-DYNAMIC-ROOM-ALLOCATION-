package com.grandvista.booking.client;

import com.grandvista.booking.dto.RoomDetailDto;
import com.grandvista.booking.dto.RoomHoldRequest;
import com.grandvista.booking.dto.RoomHoldResponse;
import com.grandvista.booking.exception.BookingException;
import com.grandvista.booking.exception.RoomNotFoundException;
import com.grandvista.booking.exception.RoomUnavailableException;
import com.grandvista.booking.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

@Component
public class RoomClient {

    private static final Logger logger = LoggerFactory.getLogger(RoomClient.class);

    private final RestTemplate restTemplate;

    @Value("${services.room.url:http://room-service}")
    private String roomServiceUrl;

    public RoomClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // NEW: Automatic Room Existence Validation via Eureka service discovery
    public RoomDetailDto verifyRoomExists(Long roomId) {
        String url = roomServiceUrl + "/api/v1/rooms/" + roomId;
        try {
            RoomDetailDto room = restTemplate.getForObject(url, RoomDetailDto.class);
            if (room == null || Boolean.FALSE.equals(room.getActive())) {
                throw new RoomNotFoundException("Room not found or inactive with ID: " + roomId);
            }
            return room;
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new RoomNotFoundException("Room not found with ID: " + roomId);
            }
            logger.error("Error verifying room {}: status={}, body={}", roomId, ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new BookingException("Failed to verify room existence: " + ex.getResponseBodyAsString(), ex);
        } catch (ResourceAccessException ex) {
            logger.error("Room Service unreachable while verifying room {}: {}", roomId, ex.getMessage());
            throw new ServiceUnavailableException("Room service is currently unavailable: " + ex.getMessage(), ex);
        }
    }

    public RoomHoldResponse createHold(RoomHoldRequest request) {
        String url = roomServiceUrl + "/api/v1/rooms/internal/hold";
        try {
            logger.info("Requesting room hold from Room Service: room={}, dates={} to {}",
                    request.getRoomId(), request.getCheckInDate(), request.getCheckOutDate());
            ResponseEntity<RoomHoldResponse> response = restTemplate.postForEntity(url, request, RoomHoldResponse.class);
            return response.getBody();
        } catch (HttpStatusCodeException ex) {
            logger.error("Failed to hold room {}: status={}, body={}", request.getRoomId(), ex.getStatusCode(), ex.getResponseBodyAsString());
            // NEW: Automatic Room Availability Validation - Propagate 404/409 accurately
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new RoomNotFoundException("Room not found with ID: " + request.getRoomId());
            }
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                throw new RoomUnavailableException("Room is unavailable for the requested dates: " + ex.getResponseBodyAsString());
            }
            throw new BookingException("Room reservation hold failed: " + ex.getResponseBodyAsString(), ex);
        } catch (ResourceAccessException ex) {
            logger.error("Room Service unreachable: {}", ex.getMessage());
            throw new ServiceUnavailableException("Unable to reach Room Service for reservation hold: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            logger.error("Error communicating with Room Service: {}", ex.getMessage());
            throw new BookingException("Unable to reach Room Service for reservation hold: " + ex.getMessage(), ex);
        }
    }

    public void confirmHold(String holdToken, Long bookingId) {
        String url = roomServiceUrl + "/api/v1/rooms/internal/hold/" + holdToken + "/confirm?bookingId=" + bookingId;
        try {
            logger.info("Confirming room hold [{}] for booking ID {}", holdToken, bookingId);
            restTemplate.postForEntity(url, null, String.class);
        } catch (Exception ex) {
            logger.error("Failed to confirm hold [{}] for booking {}: {}", holdToken, bookingId, ex.getMessage());
            throw new BookingException("Failed to confirm room reservation: " + ex.getMessage(), ex);
        }
    }

    public void releaseHold(String holdToken) {
        if (holdToken == null || holdToken.isBlank()) {
            return;
        }
        String url = roomServiceUrl + "/api/v1/rooms/internal/hold/" + holdToken + "/release";
        try {
            logger.warn("Compensating transaction: Releasing temporary room hold [{}]", holdToken);
            restTemplate.postForEntity(url, null, String.class);
        } catch (Exception ex) {
            logger.error("Compensation warning: Failed to release hold [{}]. Expiry timer will clean up: {}",
                    holdToken, ex.getMessage());
        }
    }

    // NEW: Automatic Room Availability Validation - Cancel confirmed room reservation when booking is cancelled
    public void cancelReservation(Long bookingId) {
        if (bookingId == null) {
            return;
        }
        String url = roomServiceUrl + "/api/v1/rooms/internal/reservation/" + bookingId + "/cancel";
        try {
            logger.info("Cancelling confirmed room reservation for booking ID {}", bookingId);
            restTemplate.postForEntity(url, null, String.class);
        } catch (Exception ex) {
            logger.warn("Could not cancel room reservation for booking ID {}: {}", bookingId, ex.getMessage());
        }
    }

    public RoomDetailDto getRoom(Long roomId) {
        String url = roomServiceUrl + "/api/v1/rooms/" + roomId;
        try {
            return restTemplate.getForObject(url, RoomDetailDto.class);
        } catch (Exception ex) {
            logger.warn("Could not fetch room details for ID {}: {}", roomId, ex.getMessage());
            return null;
        }
    }
}
