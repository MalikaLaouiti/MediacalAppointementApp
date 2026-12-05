package tn.tp.dev.aiassistant.doctor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

// Appelle doctor-service (resolu via Eureka) en retransmettant le token JWT du patient,
// exactement comme DoctorClient dans appointment-service.
@Component
public class RestDoctorDirectory implements DoctorDirectory {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public RestDoctorDirectory(RestTemplate restTemplate,
                               @Value("${doctor-service.url:http://doctor-service}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public List<DoctorInfo> doctors(String authHeader) {
        DoctorInfo[] body = restTemplate.exchange(baseUrl + "/doctors", HttpMethod.GET,
                entity(authHeader), DoctorInfo[].class).getBody();
        return body == null ? List.of() : Arrays.asList(body);
    }

    @Override
    public List<SlotInfo> availableSlots(Long doctorId, String authHeader) {
        SlotInfo[] body = restTemplate.exchange(baseUrl + "/doctors/" + doctorId + "/slots?availableOnly=true",
                HttpMethod.GET, entity(authHeader), SlotInfo[].class).getBody();
        return body == null ? List.of() : Arrays.asList(body);
    }

    private HttpEntity<Void> entity(String authHeader) {
        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null) {
            headers.set(HttpHeaders.AUTHORIZATION, authHeader);
        }
        return new HttpEntity<Void>(headers);
    }
}
