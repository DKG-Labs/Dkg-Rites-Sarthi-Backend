package com.sarthi.service.Impl;

import com.sarthi.constant.AppConstant;
import com.sarthi.dto.LoginRequestBasedTypeDto;
import com.sarthi.dto.MFA.MfaLoginResponseDto;
import com.sarthi.entity.UserMaster;
import com.sarthi.exception.BusinessException;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.ExceptionHelper;
import com.sarthi.repository.UserMasterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.WebRequest;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Timeout(value = 15, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class UserLoginAndExceptionHandlingTest {

    private final UserMasterRepository userMasterRepository = mock(UserMasterRepository.class);
    private final OtpService otpService = mock(OtpService.class);
    private UserServiceImpl userService;

    @BeforeEach
    void setup() {
        userService = new UserServiceImpl();
        ReflectionTestUtils.setField(userService, "userMasterRepository", userMasterRepository);
        ReflectionTestUtils.setField(userService, "otpService", otpService);
    }

    private static UserMaster makeUser(int id, String empCode, Integer ritesCode, String username, String roleName) {
        UserMaster u = new UserMaster();
        u.setUserId(id);
        u.setEmployeeCode(empCode);
        u.setRitesEmployeeCode(ritesCode);
        u.setUserName(username);
        u.setRoleName(roleName);
        u.setPassword("secret123");
        u.setStatus("Active");
        return u;
    }

    @Test
    void ieLoginSupportsTrimmedEmployeeCodeRitesCodeAndNonVendorUsername() {
        UserMaster empUser = makeUser(1, "1024", 1024, "ujjawal", "RIO Help Desk");
        UserMaster ritesFallbackUser = makeUser(2, "M0101", 9045, "sanjay", "IE");
        UserMaster usernameUser = makeUser(3, null, null, "calldesk_user", "CALL_DESK");
        UserMaster vendorUser = makeUser(4, ":V100", null, "ven_only", "Vendor");

        when(userMasterRepository.findFirstByEmployeeCode("1024")).thenReturn(Optional.of(empUser));
        when(userMasterRepository.findFirstByEmployeeCode("9045")).thenReturn(Optional.empty());
        when(userMasterRepository.findFirstByRitesEmployeeCode(9045)).thenReturn(Optional.of(ritesFallbackUser));
        when(userMasterRepository.findFirstByEmployeeCode("calldesk_user")).thenReturn(Optional.empty());
        when(userMasterRepository.findFirstByUserName("calldesk_user")).thenReturn(Optional.of(usernameUser));
        when(userMasterRepository.findFirstByEmployeeCode("ven_only")).thenReturn(Optional.empty());
        when(userMasterRepository.findFirstByUserName("ven_only")).thenReturn(Optional.of(vendorUser));
        when(otpService.generateAndSendOtp(any(UserMaster.class)))
                .thenReturn(new OtpService.OtpResult("55", "OTP sent"));

        LoginRequestBasedTypeDto trimmedReq = new LoginRequestBasedTypeDto();
        trimmedReq.setLoginType("IE");
        trimmedReq.setLoginId("  1024  ");
        trimmedReq.setPassword("secret123");
        Object res1 = userService.loginBasedOnType(trimmedReq);
        assertTrue(res1 instanceof MfaLoginResponseDto);

        LoginRequestBasedTypeDto ritesReq = new LoginRequestBasedTypeDto();
        ritesReq.setLoginType("IE");
        ritesReq.setLoginId("9045");
        ritesReq.setPassword("secret123");
        Object res2 = userService.loginBasedOnType(ritesReq);
        assertTrue(res2 instanceof MfaLoginResponseDto);

        LoginRequestBasedTypeDto unameReq = new LoginRequestBasedTypeDto();
        unameReq.setLoginType("IE");
        unameReq.setLoginId("calldesk_user");
        unameReq.setPassword("secret123");
        Object res3 = userService.loginBasedOnType(unameReq);
        assertTrue(res3 instanceof MfaLoginResponseDto);

        // Vendor account cannot bypass VENDOR login via loginType=IE
        LoginRequestBasedTypeDto vendorViaIeReq = new LoginRequestBasedTypeDto();
        vendorViaIeReq.setLoginType("IE");
        vendorViaIeReq.setLoginId("ven_only");
        vendorViaIeReq.setPassword("secret123");
        assertThrows(BusinessException.class, () -> userService.loginBasedOnType(vendorViaIeReq));

        // Null/blank loginId in VENDOR login throws BusinessException cleanly instead of NPE
        LoginRequestBasedTypeDto blankVendorReq = new LoginRequestBasedTypeDto();
        blankVendorReq.setLoginType("VENDOR");
        blankVendorReq.setLoginId(null);
        blankVendorReq.setPassword("secret123");
        assertThrows(BusinessException.class, () -> userService.loginBasedOnType(blankVendorReq));
    }

    @Test
    void exceptionHelperReturnsProperHttpStatusInsteadOf500ForInvalidCredentials() {
        ExceptionHelper helper = new ExceptionHelper();
        WebRequest req = mock(WebRequest.class);

        BusinessException badCreds = new BusinessException(new ErrorDetails(
                AppConstant.ERROR_CODE_INVALID,
                AppConstant.ERROR_TYPE_CODE_INVALID,
                AppConstant.ERROR_TYPE_INVALID,
                "Invalid login credentials."));
        ResponseEntity<Object> authResp = helper.handleBusinessException(badCreds, req);
        assertEquals(HttpStatus.UNAUTHORIZED, authResp.getStatusCode());

        BusinessException conflict = new BusinessException(new ErrorDetails(
                AppConstant.RECORD_ALREADY_EXIST,
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION,
                "Already exists"));
        assertEquals(HttpStatus.CONFLICT, helper.handleBusinessException(conflict, req).getStatusCode());

        BusinessException serverErr = new BusinessException(new ErrorDetails(
                AppConstant.ERROR_CODE_INTERNAL,
                AppConstant.ERROR_TYPE_CODE_INTERNAL,
                AppConstant.ERROR_TYPE_INTERNAL,
                "Unexpected internal failure"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, helper.handleBusinessException(serverErr, req).getStatusCode());
    }
}
