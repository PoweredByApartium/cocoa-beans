package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.Dispensers;
import net.apartium.cocoabeans.commands.GenericNode;
import org.jetbrains.annotations.ApiStatus;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;

/**
 * Where a parser annotation was found: one annotation on one element. Immutable.
 * <p>
 * This is the "what" of a factory call, {@link ParserScan} is the "where to" (the node and the layers).
 * @param element the annotated element, class, method, field
 * @param annotation the annotation being processed
 */
@ApiStatus.AvailableSince("0.0.54")
public record ParserSite(AnnotatedElement element, Annotation annotation) {

    /**
     * Same element, another annotation. For factories that unwrap container annotations
     * @param annotation the annotation to process
     * @return new site
     */
    public ParserSite withAnnotation(Annotation annotation) {
        return new ParserSite(element, annotation);
    }

    /**
     * The class that declares the element or the element itself if it is a class
     * @return declaring class
     */
    public Class<?> declaringClass() {
        if (element instanceof Class<?> clazz)
            return clazz;

        if (element instanceof Member member)
            return member.getDeclaringClass();

        throw new IllegalStateException("Unsupported element " + element);
    }

    /**
     * Read the value of the element: a field's value, or the result of a method without parameters.
     * Works for static and instance members and for non-public ones.
     * @param node the node used as the instance for non-static members
     * @return the value
     * @throws UnsupportedOperationException if the element is neither a field nor a method
     * @throws IllegalArgumentException if the element is a method that has parameters
     */
    public Object read(GenericNode node) {
        try {
            if (element instanceof Field field) {
                field.trySetAccessible();
                return field.get(Modifier.isStatic(field.getModifiers()) ? null : node);
            }

            if (element instanceof Method method) {
                if (method.getParameterCount() != 0)
                    throw new IllegalArgumentException("Method " + method + " must have no parameters");

                method.trySetAccessible();
                return method.invoke(Modifier.isStatic(method.getModifiers()) ? null : node);
            }
        } catch (IllegalAccessException | InvocationTargetException e) {
            Dispensers.dispense(e);
            return null;
        }

        throw new UnsupportedOperationException("Can't read the value of " + element);
    }

}
