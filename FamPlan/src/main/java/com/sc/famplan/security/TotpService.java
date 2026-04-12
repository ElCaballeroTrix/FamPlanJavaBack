package com.sc.famplan.security;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Base64;

@Service
public class TotpService {
    private static final int CODE_DIGITS = 6;
    private static final int TIME_PERIOD_SECONDS = 30;
    private static final int ALLOWED_TIME_PERIOD_DISCREPANCY = 1;
    private static final int SECRET_LENGTH = 32;

    private final DefaultSecretGenerator secretGenerator = new DefaultSecretGenerator(SECRET_LENGTH);
    private final DefaultCodeGenerator codeGenerator =
            new DefaultCodeGenerator(HashingAlgorithm.SHA1, CODE_DIGITS);
    private final DefaultCodeVerifier verifier = buildVerifier();
    private final ZxingPngQrGenerator qrGenerator = new ZxingPngQrGenerator();
    private final String issuer;

    public TotpService(@Value("${security.totp.issuer:FamPlan}") String issuer) {
        this.issuer = issuer;
    }

    public String generateSecret() {
        return secretGenerator.generate();
    }

    public TotpSetup generateSetupForAccount(String accountName) {
        if (accountName == null || accountName.isBlank()) {
            throw new IllegalArgumentException("Account name is required for TOTP setup");
        }

        String secret = generateSecret();
        QrData qrData = new QrData.Builder()
                .label(accountName.trim())
                .secret(secret)
                .issuer(issuer)
                .algorithm(HashingAlgorithm.SHA1)
                .digits(CODE_DIGITS)
                .period(TIME_PERIOD_SECONDS)
                .build();

        try {
            byte[] qrImage = qrGenerator.generate(qrData);
            String dataUrl = "data:" + qrGenerator.getImageMimeType() + ";base64," +
                    Base64.getEncoder().encodeToString(qrImage);

            return new TotpSetup(secret, qrData.getUri(), dataUrl);
        } catch (QrGenerationException ex) {
            throw new IllegalStateException("Failed to generate TOTP QR code", ex);
        }
    }

    public boolean verifyCode(String secret, String code) {
        if (secret == null || secret.isBlank() || code == null || !code.matches("\\d{" + CODE_DIGITS + "}")) {
            return false;
        }

        return verifier.isValidCode(secret, code);
    }

    private DefaultCodeVerifier buildVerifier() {
        DefaultCodeVerifier codeVerifier =
                new DefaultCodeVerifier(codeGenerator, new SystemTimeProvider());
        codeVerifier.setTimePeriod(TIME_PERIOD_SECONDS);
        codeVerifier.setAllowedTimePeriodDiscrepancy(ALLOWED_TIME_PERIOD_DISCREPANCY);
        return codeVerifier;
    }

    public record TotpSetup(String secret, String otpAuthUrl, String qrCodeDataUrl) {
    }
}
