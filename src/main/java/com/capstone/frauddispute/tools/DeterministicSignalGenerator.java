package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.config.CapstoneProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;

@Component
public class DeterministicSignalGenerator {

    private final String seed;

    public DeterministicSignalGenerator(CapstoneProperties props) {
        this.seed = props.tools().deterministicSeed();
    }

    public int bucket(String key, int modulo) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((seed + ":" + key).getBytes(StandardCharsets.UTF_8));
            int v = ((d[0] & 0xff) << 24) | ((d[1] & 0xff) << 16) | ((d[2] & 0xff) << 8) | (d[3] & 0xff);
            return Math.floorMod(v, modulo);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public CustomerProfile profile(String customerRef) {
        String ref = customerRef.toUpperCase();
        if (ref.contains("9F2A") || ref.startsWith("CUST-FRAUD")) {
            return CustomerProfile.FRAUD;
        }
        if (ref.startsWith("CUST-CONTRA")) {
            return CustomerProfile.CONTRADICTORY;
        }
        if (ref.startsWith("CUST-MERCH") || ref.startsWith("CUST-QUERY") || ref.startsWith("CUST-DUP") || ref.startsWith("CUST-OK")) {
            return CustomerProfile.BENIGN;
        }
        return CustomerProfile.HASHED;
    }

    public enum CustomerProfile { FRAUD, CONTRADICTORY, BENIGN, HASHED }
}
