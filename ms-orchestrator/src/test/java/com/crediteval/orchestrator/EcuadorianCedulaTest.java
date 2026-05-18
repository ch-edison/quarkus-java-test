package com.crediteval.orchestrator;

import com.crediteval.orchestrator.domain.EcuadorianCedula;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EcuadorianCedulaTest {

    @Test
    void acceptsKnownValidCedulas() {
        assertTrue(EcuadorianCedula.isValid("1710034065"));
        assertTrue(EcuadorianCedula.isValid("0926687856"));
        assertTrue(EcuadorianCedula.isValid("1722334453"));
    }

    @Test
    void rejectsWrongCheckDigit() {
        assertFalse(EcuadorianCedula.isValid("1710034060"));
    }

    @Test
    void rejectsWrongLength() {
        assertFalse(EcuadorianCedula.isValid("17100340"));
        assertFalse(EcuadorianCedula.isValid("171003406512"));
    }

    @Test
    void rejectsNonNumeric() {
        assertFalse(EcuadorianCedula.isValid("17100340AB"));
    }

    @Test
    void rejectsInvalidProvince() {
        // Province 99 is not assigned (valid: 01–24, 30)
        assertFalse(EcuadorianCedula.isValid("9910034065"));
    }

    @Test
    void rejectsNull() {
        assertFalse(EcuadorianCedula.isValid(null));
    }
}
