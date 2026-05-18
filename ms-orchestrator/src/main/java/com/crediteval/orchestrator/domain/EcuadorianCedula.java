package com.crediteval.orchestrator.domain;

/**
 * Validates an Ecuadorian "cédula" using the official Module-10 algorithm.
 *
 * Rules:
 * - 10 numeric digits
 * - First two digits = province code (01..24, or 30 for foreign residents)
 * - Third digit < 6 for natural persons
 * - Last digit is the check digit computed by Module 10 on the first 9 digits
 *   using coefficients [2,1,2,1,2,1,2,1,2]; products >= 10 are reduced by 9.
 */
public final class EcuadorianCedula {

    private EcuadorianCedula() {}

    public static boolean isValid(String cedula) {
        if (cedula == null || cedula.length() != 10) return false;
        for (int i = 0; i < 10; i++) {
            if (!Character.isDigit(cedula.charAt(i))) return false;
        }

        int province = Integer.parseInt(cedula.substring(0, 2));
        if ((province < 1 || province > 24) && province != 30) return false;

        int thirdDigit = cedula.charAt(2) - '0';
        if (thirdDigit >= 6) return false;

        int[] coefficients = {2, 1, 2, 1, 2, 1, 2, 1, 2};
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            int product = (cedula.charAt(i) - '0') * coefficients[i];
            if (product >= 10) product -= 9;
            sum += product;
        }
        int expectedCheck = (10 - (sum % 10)) % 10;
        int actualCheck = cedula.charAt(9) - '0';
        return expectedCheck == actualCheck;
    }
}
