package tn.tp.dev.appointment.client;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

// Client REST vers doctor-service. Le token JWT recu est retransmis au service appele.
@Component
public class DoctorClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public DoctorClient(RestTemplate restTemplate,
                        @Value("${doctor-service.url:http://doctor-service}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    public DoctorDto getDoctor(Long id, String authHeader) {
        return call(baseUrl + "/doctors/" + id, HttpMethod.GET, authHeader, DoctorDto.class);
    }

    public SlotDto bookSlot(Long doctorId, Long slotId, Long patientId, String patientName, String authHeader) {
        return call(baseUrl + "/doctors/" + doctorId + "/slots/" + slotId + "/book",
                HttpMethod.PUT, authHeader, SlotDto.class, Map.of("patientId", patientId, "patientName", patientName));
    }

    // Annulation d'un rendez-vous : le creneau redevient libre
    public SlotDto releaseSlot(Long doctorId, Long slotId, String authHeader) {
        return call(baseUrl + "/doctors/" + doctorId + "/slots/" + slotId + "/release",
                HttpMethod.PUT, authHeader, SlotDto.class);
    }

    private <T> T call(String url, HttpMethod method, String authHeader, Class<T> type) {
        return call(url, method, authHeader, type, null);
    }

    private <T> T call(String url, HttpMethod method, String authHeader, Class<T> type, Object body) {
        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null) {
            headers.set(HttpHeaders.AUTHORIZATION, authHeader);
        }
        try {
            return restTemplate.exchange(url, method, new HttpEntity<>(body, headers), type).getBody();
        } catch (HttpStatusCodeException e) {
            throw new ResponseStatusException(e.getStatusCode(), "doctor-service: " + e.getStatusText());
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "doctor-service indisponible");
        }
    }
}
