package tn.tp.dev.aiassistant.appointment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;

// Appelle appointment-service (via Eureka) avec le token JWT du patient :
// le chatbot ne voit donc QUE les rendez-vous de la personne connectee.
@Component
public class RestAppointmentDirectory implements AppointmentDirectory {

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public RestAppointmentDirectory(RestTemplate restTemplate,
                                    @Value("${appointment-service.url:http://appointment-service}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @Override
    public List<AppointmentInfo> myAppointments(String authHeader) {
        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null) {
            headers.set(HttpHeaders.AUTHORIZATION, authHeader);
        }
        AppointmentInfo[] body = restTemplate.exchange(baseUrl + "/appointments/me", HttpMethod.GET,
                new HttpEntity<Void>(headers), AppointmentInfo[].class).getBody();
        return body == null ? List.of() : Arrays.asList(body);
    }
}
