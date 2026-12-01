package com.shop.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/** Small factory so MVC advice and security handlers emit the same error shape. */
public final class ApiProblems {
    private ApiProblems() {
    }

    public static ProblemDetail of(HttpStatusCode status, String code, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        if (status instanceof HttpStatus hs) {
            pd.setTitle(hs.getReasonPhrase());
        }
        pd.setProperty("code", code);
        return pd;
    }
}
