package com.example.rafiq.auth.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;

import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import jakarta.validation.ConstraintViolation;

class SignupRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    //the validator factory is built once for the whole test class
    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    //close the validator factory after finishing
    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    //A valid email and password produce no constraint violations.
    @Test
    void acceptsValidSignupRequest() {
        SignupRequest request = new SignupRequest();
        request.setEmail("student@example.edu");
        request.setPassword("a-long-passphrase");
        request.setUsername("Rafiq_2026");

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertTrue(violations.isEmpty());
    }

    //An invalid email produces a violation on the email field.
    @Test
    void rejectsInvalidEmail() {
        SignupRequest request = new SignupRequest();
        request.setEmail("not-an-email");
        request.setPassword("a-long-passphrase");

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(
                violations.stream()
                        .anyMatch(violation -> violation.getPropertyPath().toString().equals("email")));
    }

    //A password shorter than 10 characters produces a violation on password.
    @Test
    void rejectsPasswordShorterThanTenCharacters() {
        SignupRequest request = new SignupRequest();
        request.setEmail("student@example.edu");
        request.setPassword("short");

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(
                violations.stream()
                        .anyMatch(violation -> violation.getPropertyPath().toString().equals("password")));
    }


    @Test
    void rejectBlankEmail() {
        SignupRequest request = new SignupRequest();
        request.setEmail("");
        request.setPassword("");
        request.setUsername("Rafiq");

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());

        assertTrue(
                violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("email"))
        );

        assertTrue(
                violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("password"))
        );
    }


    @Test
    void rejectLongEmailAndPassword()
    {
        SignupRequest request = new SignupRequest();
        request.setEmail("egwbgklhwegwhjvbgfhjwkavbwjalvbwJHBVWJBVhwjLBIWHGFiuwoHEFUIOWBHfiuwoeBUVHEWBVhwjEBGFHWBFohiw" +
                "BEVHOWBVWJV WJKV BJKD VwjVBWHJBFowEBHGHWBEcvowebvHOWIBVWHOVBdJVBDSJKNBVeGWEGIHBWLGBvWIOEVBWBVHJVBdSHJL" +
                "VBSHJLVBhjSVBUOSVGyuoDGVBKSB LHJKsbvHUOsgFVBslcnkbvS:nlxmcopspiHWNGfWEFWGhOP;NWVOW;VHNOP[Jobigp[RGHBPs" +
                "dVSGVUIWOEGHpiQEGFIPQGCqYUOCQVBD");

        request.setPassword("ghlbeqjwvnwhQLVBHLCVBdlvbHbvagiulaebcvkhvEBHCbohbshoAVBhuoDGVouygfYUAOSGFyuoAGcyouAVBchVHJ" +
                "ioWEGHWOIHFGoeuiWHFUIPWEGHFuiWPEGFEUWIGFWUICGBEWJKLGBWPJIGHBWUIEGFHiWUEFDVGVGWVuoiWGBFOUYIWEGFywoHCBJI" +
                "WHVBiWOQUEFGUTUIPGBVdKSHJLGFYUOEWFGXVBxhjSVByuoDSGvySUOGFyOGFEyouGBFhjdSVB");

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());

        assertTrue(
                violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("password")
                && violation.getConstraintDescriptor().getAnnotation() instanceof Size)
        );

        assertTrue(
                violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("email")
                && violation.getConstraintDescriptor().getAnnotation() instanceof Size)
        );
    }

    @Test
    void rejectNullEmailAndPassword() {
        SignupRequest request = new SignupRequest();
        request.setEmail(null);
        request.setPassword(null);
        request.setUsername(null);

        Set<ConstraintViolation<SignupRequest>> violations =
                validator.validate(request);

        assertFalse(violations.isEmpty());

        assertTrue(
                violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("email"))
        );

        assertTrue(violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("password")));
        assertTrue(violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals("username")));
    }

    @Test
    void rejectsUsernameThatDoesNotStartWithALetter() {
        assertUsernameInvalid("1rafiq");
    }

    @Test
    void rejectsUsernameContainingDisallowedCharacters() {
        assertUsernameInvalid("rafiq-name");
    }

    @Test
    void rejectsUsernameOutsideAllowedLength() {
        assertUsernameInvalid("ab");
        assertUsernameInvalid("a" + "b".repeat(30));
    }

    @Test
    void rejectsBlankUsername() {
        assertUsernameInvalid("   ");
    }

    private void assertUsernameInvalid(String username) {
        SignupRequest request = new SignupRequest();
        request.setEmail("student@example.edu");
        request.setPassword("a-long-passphrase");
        request.setUsername(username);

        Set<ConstraintViolation<SignupRequest>> violations = validator.validate(request);

        assertTrue(
                violations.stream()
                        .anyMatch(violation -> violation.getPropertyPath().toString().equals("username")),
                "Expected username to be invalid: " + username
        );
    }

}
