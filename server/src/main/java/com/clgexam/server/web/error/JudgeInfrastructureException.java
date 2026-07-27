package com.clgexam.server.web.error;

public class JudgeInfrastructureException extends RuntimeException {

    public JudgeInfrastructureException(String message) {
        super(message);
    }

    public JudgeInfrastructureException(String message, Throwable cause) {
        super(message, cause);
    }
}
