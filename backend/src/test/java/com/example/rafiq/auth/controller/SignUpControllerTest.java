package com.example.rafiq.auth.controller;

import com.example.rafiq.auth.api.SignupAck;
import com.example.rafiq.auth.api.SignupRequest;
import com.example.rafiq.auth.service.SignUpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SignUpControllerTest {

    private static final String GENERIC_MESSAGE =
            "If an account can be created with this email, we’ll send you instructions.";

    private SignUpService signUpService;
    private SignUpController controller;

    @BeforeEach
    void setUp() {
        signUpService = mock(SignUpService.class);
        controller = new SignUpController(signUpService);
    }

    @Test
    void returnsSameGenericAcknowledgmentForSignupAttempts() {
        SignupRequest request = new SignupRequest();
        request.setEmail("student@example.edu");
        request.setPassword("a-long-passphrase");
        request.setUsername("student_1");

        ResponseEntity<SignupAck> firstResponse = controller.signup(request);
        ResponseEntity<SignupAck> secondResponse = controller.signup(request);

        assertEquals(HttpStatus.OK, firstResponse.getStatusCode());
        assertEquals(firstResponse.getStatusCode(), secondResponse.getStatusCode());
        assertNotNull(firstResponse.getBody());
        assertNotNull(secondResponse.getBody());
        assertEquals(GENERIC_MESSAGE, firstResponse.getBody().getMessage());
        assertEquals(firstResponse.getBody().getMessage(), secondResponse.getBody().getMessage());
        verify(signUpService, org.mockito.Mockito.times(2))
                .register("student@example.edu", "a-long-passphrase", "student_1");
    }
}
