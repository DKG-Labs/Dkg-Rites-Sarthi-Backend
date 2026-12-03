package com.sarthi.exception;

import com.sarthi.constant.AppConstant;
import com.sarthi.util.ResponseBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;

@ControllerAdvice
public class ExceptionHelper {

    private static final Logger logger = LoggerFactory.getLogger(ExceptionHelper.class);

    @ExceptionHandler(value = { InvalidInputException.class })
    public ResponseEntity<Object> handleInvalidInputException(InvalidInputException ex, WebRequest request) {
        ex.printStackTrace();
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(ex.getErrorDetails()),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(value = { UnauthorizedException.class })
    public ResponseEntity<Object> handleUnauthorizedException(UnauthorizedException ex, WebRequest request) {
        ex.printStackTrace();
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(ex.getErrorDetails()),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(value = { BusinessException.class })
    public ResponseEntity<Object> handleBusinessException(BusinessException ex, WebRequest request) {
        ErrorDetails details = ex.getErrorDetails();
        int errorCode = details != null ? details.getErrorCode() : AppConstant.INTER_SERVER_ERROR;
        String msg = details != null && details.getMessage() != null ? details.getMessage() : ex.getMessage();
        String lowerMsg = msg != null ? msg.toLowerCase(java.util.Locale.ROOT) : "";

        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
        if (errorCode == AppConstant.RECORD_ALREADY_EXIST) {
            status = HttpStatus.CONFLICT;
        } else if (errorCode == AppConstant.ACCESS_DENIED || errorCode == AppConstant.UNAUTHORIZED_ACTION) {
            status = HttpStatus.FORBIDDEN;
        } else if (errorCode == AppConstant.NO_RECORD_FOUND || errorCode == AppConstant.USER_NOT_FOUND || errorCode == 404) {
            status = HttpStatus.NOT_FOUND;
        } else if (errorCode == AppConstant.ERROR_CODE_INVALID
                && (lowerMsg.contains("credential") || lowerMsg.contains("inactive") || lowerMsg.contains("unauthorized"))) {
            status = HttpStatus.UNAUTHORIZED;
        } else if (errorCode == AppConstant.ERROR_CODE_INVALID
                || errorCode == AppConstant.INVALID_INPUT
                || errorCode == AppConstant.ERROR_CODE_VALIDATION
                || errorCode == AppConstant.USER_INVALID_INPUT
                || errorCode == AppConstant.USER_ALREADY_EXISTS
                || errorCode == AppConstant.ERROR_CODE_MISSING_FIELDS
                || (details != null && details.getErrorTypeCode() == AppConstant.ERROR_TYPE_CODE_INVALID)
                || errorCode == 400) {
            status = HttpStatus.BAD_REQUEST;
        }

        if (status.is5xxServerError()) {
            logger.error("Business server error (code={}): {}", errorCode, msg, ex);
        } else {
            logger.warn("Business validation rejected request (status={}, code={}): {}", status.value(), errorCode, msg);
        }
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(details), status);
    }

    @ExceptionHandler(value = { FilesNotFoundException.class })
    public ResponseEntity<Object> handleFilesNotFoundException(BusinessException ex, WebRequest request) {
        ex.printStackTrace();
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(ex.getErrorDetails()), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(value = { org.springframework.dao.DataIntegrityViolationException.class })
    public ResponseEntity<Object> handleDataIntegrityViolationException(org.springframework.dao.DataIntegrityViolationException ex, WebRequest request) {
        logger.error("Data integrity violation: ", ex);
        String msg = ex.getMessage();
        if (ex.getCause() != null && ex.getCause().getMessage() != null) {
            msg = ex.getCause().getMessage();
        }
        
        String userFriendlyMessage = "Record already exists or invalid data provided.";
        if (msg != null) {
            String upper = msg.toUpperCase();
            if (upper.contains("SHORT_NAME")) {
                userFriendlyMessage = "Short Name already registered. Please enter a unique Short Name.";
            } else if (upper.contains("EMPLOYEE_CODE") || upper.contains("RITES_EMPLOYEE_CODE")) {
                userFriendlyMessage = "Employee Code already registered. Please enter a unique Employee Code.";
            } else if (upper.contains("EMAIL")) {
                userFriendlyMessage = "Email address already registered. Please enter a unique Email.";
            } else if (upper.contains("MOBILE")) {
                userFriendlyMessage = "Mobile number already registered.";
            } else if (upper.contains("DUPLICATE ENTRY")) {
                java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("Duplicate entry '([^']+)'").matcher(msg);
                if (matcher.find()) {
                    userFriendlyMessage = "'" + matcher.group(1) + "' is already registered in the system.";
                } else {
                    userFriendlyMessage = "Record already exists with these details.";
                }
            }
        }
        
        ErrorDetails errorDetails = new ErrorDetails(400,
                400,
                AppConstant.ERROR_TYPE_ERROR, userFriendlyMessage);
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(value = { Exception.class })
    public ResponseEntity<Object> handleException(Exception ex, WebRequest request) {
        String exceptionName = ex.getClass().getName();
        String causeName = ex.getCause() != null ? ex.getCause().getClass().getName() : "";
        
        if (exceptionName.contains("ClientAbortException") || 
            exceptionName.contains("AsyncRequestNotUsableException") || 
            causeName.contains("ClientAbortException")) {
            logger.warn("Client aborted the connection (ignored): {}", ex.getMessage());
            return null;
        }

        logger.error("Unhandled server exception: ", ex);

        String message = "An unexpected error occurred while processing your request. Please try again later or contact support.";
        ErrorDetails errorDetails = new ErrorDetails(AppConstant.INTER_SERVER_ERROR,
                AppConstant.ERROR_TYPE_CODE_INTERNAL,
                AppConstant.ERROR_TYPE_ERROR, message);
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails),
                HttpStatus.INTERNAL_SERVER_ERROR);

    }

    @ExceptionHandler(value = { EmailNotSentException.class })
    public ResponseEntity<Object> handleEmailNotSentException(EmailNotSentException ex, WebRequest request) {
        ex.printStackTrace();
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(ex.getErrorDetails()),
                HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(value = { org.springframework.web.multipart.MaxUploadSizeExceededException.class })
    public ResponseEntity<Object> handleMaxUploadSizeExceededException(org.springframework.web.multipart.MaxUploadSizeExceededException ex, WebRequest request) {
        logger.error("Upload size exceeded: ", ex);
        ErrorDetails errorDetails = new ErrorDetails(HttpStatus.PAYLOAD_TOO_LARGE.value(),
                AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_ERROR, "Uploaded file or total request size exceeds server limit.");
        return new ResponseEntity<Object>(ResponseBuilder.getErrorResponse(errorDetails),
                HttpStatus.PAYLOAD_TOO_LARGE);
    }

}
