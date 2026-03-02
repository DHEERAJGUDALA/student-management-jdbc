package com.studentdb.exception;
public class DuplicateEntityException extends DatabaseException {
    public DuplicateEntityException(String message) {
        super(message);
    }
    public DuplicateEntityException(String message, Throwable cause) {
        super(message, cause);
    }
}