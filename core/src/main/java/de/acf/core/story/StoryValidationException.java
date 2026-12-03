package de.acf.core.story;

import de.acf.core.AcfException;

import java.util.List;

/** Die Story verletzt eine oder mehrere inhaltliche Regeln. */
public final class StoryValidationException extends AcfException {

    private final List<String> errors;

    public StoryValidationException(List<String> errors) {
        super("Die Story ist ungültig:\n - " + String.join("\n - ", errors));
        this.errors = List.copyOf(errors);
    }

    public List<String> errors() {
        return errors;
    }
}
