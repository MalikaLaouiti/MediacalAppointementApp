package tn.tp.dev.doctor;

import io.restassured.module.mockmvc.RestAssuredMockMvc;
import tn.tp.dev.doctor.doctor.*;
import tn.tp.dev.doctor.slot.SlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;

import java.util.Optional;

// Classe de base des tests generes par Spring Cloud Contract
public abstract class BaseClass {

    @BeforeEach
    public void setup() {
        DoctorRepository doctorRepository = Mockito.mock(DoctorRepository.class);
        SlotRepository slotRepository = Mockito.mock(SlotRepository.class);
        Mockito.when(doctorRepository.findById(1L))
                .thenReturn(Optional.of(new Doctor(1L, "Dr. Ahmed Ben Ali", "Cardiologie", null, null, null, null, null)));

        RestAssuredMockMvc.standaloneSetup(new DoctorController(new DoctorService(doctorRepository, slotRepository)));
    }
}
