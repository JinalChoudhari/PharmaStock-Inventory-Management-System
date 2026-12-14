package com.pharmastock.controller;

import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.net.URI;

/** Business-rule violations on normal pages go back to the previous page with an error banner. */
@ControllerAdvice(basePackages = "com.pharmastock.controller")
@Order(Ordered.LOWEST_PRECEDENCE)
public class WebExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public String business(BusinessException ex, HttpServletRequest req) {
        return flashBack(req, ex.getMessage());
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public String concurrency(ConcurrencyFailureException ex, HttpServletRequest req) {
        return flashBack(req, "Stock was changed by another user at the same moment. Please review and try again.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String tooLarge(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        return flashBack(req, "The uploaded file is too large (limit 5 MB).");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public String notFound(ResourceNotFoundException ex, HttpServletRequest req, jakarta.servlet.http.HttpServletResponse resp) {
        resp.setStatus(HttpStatus.NOT_FOUND.value());
        req.setAttribute("message", ex.getMessage());
        return "error/404";
    }

    private String flashBack(HttpServletRequest req, String message) {
        RequestContextUtils.getOutputFlashMap(req).put("error", message);
        return "redirect:" + backUrl(req);
    }

    private String backUrl(HttpServletRequest req) {
        String referer = req.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getRawPath();
                if (path != null && path.startsWith("/") && !path.startsWith("//")) {
                    return path + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                }
            } catch (IllegalArgumentException ignored) {
                // fall through to the default
            }
        }
        return "/dashboard";
    }
}
