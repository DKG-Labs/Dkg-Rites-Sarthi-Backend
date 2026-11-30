package com.sarthi.mapping;

import com.sarthi.constant.AppConstant;
import com.sarthi.exception.ErrorDetails;
import com.sarthi.exception.InvalidInputException;

/**
 * A mapping save that breaks a business rule. Handled centrally as InvalidInputException (400, message shown as-is);
 * getMessage() also returns the text for controllers that catch Exception and return ex.getMessage().
 */
public class MappingValidationException extends InvalidInputException {

    private final String message;

    public MappingValidationException(String message) {
        super(new ErrorDetails(org.springframework.http.HttpStatus.BAD_REQUEST.value(), AppConstant.ERROR_TYPE_CODE_VALIDATION,
                AppConstant.ERROR_TYPE_VALIDATION, message));
        this.message = message;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
