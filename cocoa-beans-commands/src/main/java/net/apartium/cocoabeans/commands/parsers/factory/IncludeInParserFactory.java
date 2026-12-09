package net.apartium.cocoabeans.commands.parsers.factory;

import net.apartium.cocoabeans.commands.parsers.*;
import net.apartium.cocoabeans.reflect.ClassUtils;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.lang.reflect.*;
import java.util.*;

/**
 * Handles {@link IncludeInParser}, each field or method (and the elements of a collection value)
 * is included in the group's parser as soon as it is scanned.
 * Stateless: everything it needs comes from the context.
 */
@ApiStatus.Internal
public class IncludeInParserFactory implements ParserFactory {

    @Override
    public @NonNull Collection<ParserResult> getArgumentParser(ParserSite site, ParserScan scan) {
        if (!(site.annotation() instanceof IncludeInParser includeInParser))
            return Collections.emptyList();

        AnnotatedElement element = site.element();
        if (!(element instanceof Field) && !(element instanceof Method))
            return Collections.emptyList();

        boolean isField = element instanceof Field;
        Class<?> declaringClass = ((Member) element).getDeclaringClass();

        Object value = site.read(scan.node());
        if (value == null)
            throw new NullPointerException(isField
                    ? "Field " + element + " is set to null"
                    : "Method " + ((Method) element).getName() + " returns null"
            );


        ParserLayers layers = scan.getParsers(includeInParser.value());

        ArgumentParser<?> base = layers.current()
                .filter(current -> includeInParser.inherit() || current.isRegisteredBy(declaringClass))
                .or(() -> includeInParser.inherit() ? layers.outer().findFirst() : Optional.empty())
                .map(LayeredParser::parser)
                .orElseGet(() -> createEmpty(includeInParser, declaringClass));

        if (base == null)
            throw new IllegalArgumentException("No parser found for " + element);

        if (!(base instanceof IncludableParser<?> includable))
            throw new IllegalArgumentException("Parser " + base.getClass().getName() + " can't include " + (isField ? "field" : "method"));

        validate(element, isField, includable.includeType(), value);

        return List.of(new ParserResult(include(includable, value), Scope.ALL));
    }

    private static void validate(AnnotatedElement element, boolean isField, Class<?> includeType, Object value) {
        String kind = isField ? "Field " : "Method ";

        if (!(value instanceof Collection<?> values)) {
            if (!includeType.isInstance(value))
                throw new IllegalArgumentException(kind + element + " has a value that is not an instance of " + includeType.getName());
            return;
        }

        for (Object item : values) {
            if (item == null)
                throw new NullPointerException(kind + element + " has a null element");

            if (!includeType.isInstance(item))
                throw new IllegalArgumentException(kind + element + " has an element that is not an instance of " + includeType.getName() + ": " + item.getClass().getName());
        }
    }

    @SuppressWarnings("unchecked")
    private static ArgumentParser<?> include(IncludableParser<?> parser, Object value) {
        if (value instanceof Collection<?> values)
            return ((IncludableParser<Object>) parser).include((Collection<Object>) values);

        return ((IncludableParser<Object>) parser).include(value);
    }

    @SuppressWarnings("unchecked")
    @NotNull
    private static <T> ArgumentParser<T> createEmpty(IncludeInParser includeInParser, Class<?> declaringClass) {
        IncludeInParser declaration = findDeclaration(includeInParser.value(), declaringClass);
        if (declaration == null)
            throw new IllegalArgumentException("No parser declared for " + declaringClass.getName());

        try {
            if (!ArgumentParser.class.isAssignableFrom(declaration.parser()))
                throw new IllegalArgumentException("Parser " + declaration.parser().getName() + " is not an ArgumentParser");

            return (ArgumentParser<T>) declaration.parser()
                    .getConstructor(String.class, int.class)
                    .newInstance(declaration.value(), declaration.priority());
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Can't create parser " + declaration.parser().getName(), e);
        }
    }

    private static IncludeInParser findDeclaration(String group, Class<?> clazz) {
        for (Class<?> c : ClassUtils.getSuperClassAndInterfaces(clazz)) {
            List<AnnotatedElement> members = new ArrayList<>(List.of(c.getDeclaredFields()));
            members.addAll(List.of(c.getDeclaredMethods()));

            for (AnnotatedElement member : members) {
                IncludeInParser annotation = member.getAnnotation(IncludeInParser.class);
                if (annotation == null || !annotation.value().equals(group))
                    continue;

                if (annotation.parser() != IncludableParser.class)
                    return annotation;
            }
        }

        return null;
    }

}
