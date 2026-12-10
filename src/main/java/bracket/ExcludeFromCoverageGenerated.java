package bracket;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method that coverage should ignore: a checkRep or precondition check,
 * whose failure branches cannot be reached from valid input. JaCoCo skips any method with an annotation
 * whose name contains "Generated", which is why this name ends that way.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
@interface ExcludeFromCoverageGenerated {}
