package com.sarthi.service.Impl;

import com.sarthi.entity.UserMaster;
import com.sarthi.entity.mfa.LoginOtp;
import com.sarthi.repository.mfa.LoginOtpRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;

/**
 * Login OTP by SMS.
 *
 *  User has a mobile number:  only the SMS code is accepted (no default OTP). If the SMS cannot be sent, the user resends.
 *  User has no mobile number: only the default OTP 123456 is accepted.
 */
@Service
public class OtpService {

    static final String DEFAULT_OTP = "123456";

    private final LoginOtpRepository loginOtpRepository;
    private final SmsService smsService;
    private final SecureRandom secureRandom = new SecureRandom();

    public OtpService(LoginOtpRepository loginOtpRepository, SmsService smsService) {
        this.loginOtpRepository = loginOtpRepository;
        this.smsService = smsService;
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class OtpResult {
        private String transactionId;
        private String noticeMessage;
    }

    public OtpResult generateAndSendOtp(UserMaster user) {

        String mobileNumber = user.getMobileNumber();
        boolean hasMobile = mobileNumber != null && !mobileNumber.trim().isEmpty();
        Long userId = Long.valueOf(user.getUserId());

        String otp = hasMobile ? String.valueOf(100000 + secureRandom.nextInt(900000)) : DEFAULT_OTP;

        boolean smsSubmitted = false;
        String messageId = null;
        String reason = null;

        if (!hasMobile) {
            reason = "no mobile";
        } else {
            try {
                messageId = smsService.sendOtp(mobileNumber.trim(), otp);
                smsSubmitted = true;
            } catch (Exception e) {
                reason = "send failed: " + e.getMessage();
            }
        }

        String noticeMessage;
        if (!hasMobile) {
            noticeMessage = "Mobile number not registered. Please enter default OTP 123456 to login.";
        } else if (smsSubmitted) {
            String m = mobileNumber.trim();
            String last4 = m.length() >= 4 ? m.substring(m.length() - 4) : m;
            noticeMessage = "OTP sent to your registered mobile number ending with •••• " + last4 + ".";
        } else {
            noticeMessage = "Could not send the OTP by SMS right now. Please tap Resend OTP.";
        }

        LoginOtp loginOtp = new LoginOtp();
        loginOtp.setUserId(userId);
        loginOtp.setOtp(otp);
        loginOtp.setDefaultAllowed(false);
        loginOtp.setUsedDefault(false);
        loginOtp.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        loginOtp.setAttemptCount(0);
        loginOtp.setUsed(false);
        loginOtp.setCreatedAt(LocalDateTime.now());

        LoginOtp savedOtp = loginOtpRepository.save(loginOtp);

        // The full mobile number is never logged
        System.out.println("[SARTHI MFA OTP] User: "
                + (user.getEmployeeCode() != null ? user.getEmployeeCode() : user.getUsername())
                + " | Mobile: " + maskMobile(mobileNumber)
                + " | OTP: " + savedOtp.getOtp()
                + (smsSubmitted
                    ? " | SMS submitted to XpertSMS (messageid " + messageId + ")"
                    : " | No SMS (" + reason + ")"));

        return new OtpResult(String.valueOf(savedOtp.getId()), noticeMessage);
    }

    private static String maskMobile(String mobile) {
        if (mobile == null || mobile.trim().isEmpty()) return "N/A";
        String m = mobile.trim();
        return m.length() <= 4 ? "****" : "******" + m.substring(m.length() - 4);
    }
}
