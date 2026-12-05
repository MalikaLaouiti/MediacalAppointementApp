package tn.tp.dev.appointment;

import tn.tp.dev.appointment.client.DoctorClient;
import tn.tp.dev.appointment.client.DoctorDto;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;

// Le test utilise le stub genere par doctor-service (mvn clean install), pas le vrai service
@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.loadbalancer.enabled=false",
        "doctor-service.url=http://localhost:8090",
        // Les tests utilisent une base H2 en memoire : MySQL n'a pas besoin d'etre demarre
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureStubRunner(
        ids = "tn.tp.dev:doctor-service:+:stubs:8090",
        stubsMode = StubRunnerProperties.StubsMode.LOCAL
)
public class DoctorClientContractTest {

    @Autowired
    private DoctorClient doctorClient;

    @Test
    void shouldReturnStubbedDoctor() {
        DoctorDto doctor = doctorClient.getDoctor(1L, null);
        Assertions.assertEquals("Dr. Ahmed Ben Ali", doctor.name());
        Assertions.assertEquals("Cardiologie", doctor.specialty());
    }
}
