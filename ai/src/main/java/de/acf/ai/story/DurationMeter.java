package de.acf.ai.story;

import de.acf.core.story.Story;
import de.acf.core.task.CancellationToken;

/** Misst die echte Videolänge einer Story nach der Sprachausgabe (Audiolängen + Pausen). */
@FunctionalInterface
public interface DurationMeter {

    double measure(Story story, CancellationToken token);
}
