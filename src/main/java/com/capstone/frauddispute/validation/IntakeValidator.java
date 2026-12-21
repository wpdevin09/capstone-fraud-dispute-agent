package com.capstone.frauddispute.validation;

import com.capstone.frauddispute.domain.CaseIntake;
import com.capstone.frauddispute.domain.TransactionInfo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class IntakeValidator {

    public static final Pattern MASKED_REF = Pattern.compile("^[A-Z]{2,6}-[A-Z0-9]{2,}(-[A-Z0-9]+)*$");
    public static final Set<String> CURRENCIES = Set.of("USD", "EUR", "GBP", "INR", "AUD", "CAD", "SGD");

    private final PiiGuard piiGuard;

    public IntakeValidator(PiiGuard piiGuard) {
        this.piiGuard = piiGuard;
    }

    public void validate(CaseIntake intake) {
        List<String> errors = new ArrayList<>();
        if (!MASKED_REF.matcher(intake.customerRef()).matches()) {
            errors.add("customerRef must be a masked/tokenised reference such as CUST-9F2A");
        }
        if (!Boolean.TRUE.equals(intake.claim().consentToInvestigate())) {
            errors.add("claim.consentToInvestigate must be true");
        }
        if (piiGuard.containsPii(intake.statement())) {
            errors.add("statement appears to contain personal data (email, card number or phone); remove or mask it");
        }
        if (intake.claim().note() != null && piiGuard.containsPii(intake.claim().note())) {
            errors.add("claim.note appears to contain personal data; remove or mask it");
        }
        Set<String> ids = new HashSet<>();
        for (TransactionInfo t : intake.transactions()) {
            if (!ids.add(t.transactionId())) {
                errors.add("transactionId must be unique within a case: " + t.transactionId());
            }
            if (!CURRENCIES.contains(t.currency())) {
                errors.add("currency not allowed: " + t.currency() + " (allowed " + CURRENCIES + ")");
            }
            if (!MASKED_REF.matcher(t.merchant()).matches()) {
                errors.add("merchant must be a masked reference such as MRC-STREAM-14: " + t.merchant());
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Case intake validation failed", errors);
        }
    }
}
