package net.apartium.cocoabeans.commands.parsers.factory;

import net.apartium.cocoabeans.commands.parsers.*;
import net.apartium.cocoabeans.reflect.ClassUtils;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Handles {@link IncludeInParser}, each field is included in the group's parser as soon as it is scanned.
 * Stateless: everything it needs comes from the context.
 */
@ApiStatus.Internal
public class IncludeInParserFactory implements ParserFactory {

    @Override
    public @NonNull Collection<ParserResult> getArgumentParser(ParserSite site, ParserScan scan) {
        if (!(site.annotation() instanceof IncludeInParser includeInParser))
            return Collections.emptyList();

        if (!(site.element() instanceof Field field))
            return Collections.emptyList();

        Object value = site.read(scan.node());
        if (value == null)
            throw new NullPointerException("Field " + field + " is null");


        ParserLayers layers = scan.getParsers(includeInParser.value());

        ArgumentParser<?> base = layers.current()
                .or(() -> includeInParser.inherit() ? layers.outer().findFirst() : Optional.empty())
                .map(LayeredParser::parser)
                .orElseGet(() -> createEmpty(includeInParser, field));

        if (base == null)
            throw new IllegalArgumentException("No parser found for " + field);

        if (!(base instanceof IncludableParser<?> includable))
            throw new IllegalArgumentException("Parser " + base.getClass().getName() + " can't include fields");

        if (!includable.includeType().isInstance(value))
            throw new IllegalArgumentException("Field " + field + " is not an instance of " + includable.includeType().getName());

        return List.of(new ParserResult(include(includable, value), Scope.ALL));
    }

    @SuppressWarnings("unchecked")
    private static ArgumentParser<?> include(IncludableParser<?> parser, Object value) {
        return ((IncludableParser<Object>) parser).include(value);
    }

    @SuppressWarnings("unchecked")
    @NotNull
    private static <T> ArgumentParser<T> createEmpty(IncludeInParser includeInParser, Field field) {
        IncludeInParser declaration = findDeclaration(includeInParser.value(), field.getDeclaringClass());
        if (declaration == null)
            throw new IllegalArgumentException("No parser declared for " + field);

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
            for (Field field : c.getDeclaredFields()) {
                IncludeInParser annotation = field.getAnnotation(IncludeInParser.class);
                if (annotation == null || !annotation.value().equals(group))
                    continue;

                if (annotation.parser() != IncludableParser.class)
                    return annotation;
            }
        }

        return null;
    }

}
