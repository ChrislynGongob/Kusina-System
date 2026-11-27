package restaurant;

/** Custom checked exception for validation and lookup errors. */
public class InvalidInputException extends Exception {
    public InvalidInputException(String message) { super(message); }
}
