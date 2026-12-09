package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.reflect.ClassUtils;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A factory associated with specific annotations to create argument parsers based on annotations present in the command class
 * @see WithParserFactory
 * @see SourceParserFactory
 * @see CommandParserFactory
 */
@ApiStatus.AvailableSince("0.0.30")
public interface ParserFactory {

    /**
     * Scan a class and register its parsers into the scan current layer.
     * Parsers are registered as soon as they are found, so factories can see what was registered before them
     * through {@link ParserScan#getParsers(String)}.
     * <p>
     * The scan goes from the lowest to the highest precedence, the last registration wins:
     * interfaces, then super classes, then the class itself; and for each of them its annotations, then its methods, then its fields.
     * @param scan parser scan
     * @param clazz target class
     * @param parserFactories parser factories for caching
     */
    @ApiStatus.AvailableSince("0.0.37")
    static void findClassParsers(ParserScan scan, Class<?> clazz, Map<Class<? extends ParserFactory>, ParserFactory> parserFactories) {
        List<Class<?>> classes = new ArrayList<>(ClassUtils.getSuperClassAndInterfaces(clazz));
        Collections.reverse(classes);

        for (Class<?> c : classes) {
            registerParsers(scan, c, true, parserFactories);

            for (Method method : c.getMethods()) {
                try {
                    Method target = clazz.getMethod(method.getName(), method.getParameterTypes());
                    for (Annotation annotation : method.getAnnotations())
                        registerAnnotationParsers(scan, new ParserSite(target, annotation), true, parserFactories);
                } catch (NoSuchMethodException ignored) {
                    // ignored
                }
            }

            for (Method method : c.getDeclaredMethods()) {
                if (Modifier.isPublic(method.getModifiers()) || method.isSynthetic())
                    continue;

                registerParsers(scan, method, true, parserFactories);
            }

            for (Field field : c.getDeclaredFields())
                registerParsers(scan, field, true, parserFactories);
        }
    }

    /**
     * Register the parsers of every annotation on an element into the scan current layer,
     * a later annotation replaces an earlier one with the same keyword
     * @param scan parser scan
     * @param element annotated element, class, method, field
     * @param limitToClassParsers limit to class parsers only
     * @param parserFactories parser factories for caching
     */
    @ApiStatus.AvailableSince("0.0.54")
    static void registerParsers(ParserScan scan, AnnotatedElement element, boolean limitToClassParsers, Map<Class<? extends ParserFactory>, ParserFactory> parserFactories) {
        for (Annotation annotation : element.getAnnotations())
            registerAnnotationParsers(scan, new ParserSite(element, annotation), limitToClassParsers, parserFactories);
    }

    /**
     * Register the parsers of one annotation into the scan current layer
     * @param scan parser scan
     * @param site the annotation and the element it is on
     * @param limitToClassParsers limit to class parsers only
     * @param parserFactories parser factories for caching
     */
    @ApiStatus.AvailableSince("0.0.54")
    static void registerAnnotationParsers(ParserScan scan, ParserSite site, boolean limitToClassParsers, Map<Class<? extends ParserFactory>, ParserFactory> parserFactories) {
        Annotation annotation = site.annotation();

        Class<? extends ParserFactory> parserFactoryClass = ParserFactory.getParserFactoryClass(annotation);

        if (parserFactoryClass == null)
            return;

        ParserFactory parserFactory = parserFactories.computeIfAbsent(
                parserFactoryClass,
                clazz -> ParserFactory.createFromAnnotation(annotation, limitToClassParsers)
        );

        if (parserFactory == null)
            return;

        for (ParserFactory.ParserResult parseResult : parserFactory.getArgumentParser(site, scan)) {
            if (!parseResult.scope().isClass() && limitToClassParsers)
                continue;

            scan.register(parseResult.parser(), site);
        }
    }

    /**
     * Get the class of the parser factory from an annotation
     * @param annotation The annotation that has a CommandParserFactory
     * @return The class of the parser factory
     */
    @ApiStatus.AvailableSince("0.0.37")
    static Class<? extends ParserFactory> getParserFactoryClass(Annotation annotation) {
        CommandParserFactory commandParserFactory = annotation.annotationType().getAnnotation(CommandParserFactory.class);
        return commandParserFactory == null ? null : commandParserFactory.value();
    }

    /**
     * Create a parser factory from an annotation
     * @param annotation The annotation that has a CommandParserFactory
     * @param onlyClassParser Whether to only create parsers for classes
     * @return The created parser factory
     */
    @ApiStatus.AvailableSince("0.0.37")
    static ParserFactory createFromAnnotation(Annotation annotation, boolean onlyClassParser) {
        if (annotation == null)
            return null;

        CommandParserFactory commandParserFactory = annotation.annotationType().getAnnotation(CommandParserFactory.class);
        if (commandParserFactory == null)
            return null;

        if (!commandParserFactory.scope().isClass() && onlyClassParser)
            return null;

        try {
            return commandParserFactory.value().getConstructor().newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException | NoSuchMethodException e) {
            throw new RuntimeException("Failed to instantiate parser factory: " + commandParserFactory.value(), e);
        }
    }

    /**
     * Construct argument parsers for the given annotation
     * @param site the annotation and the element it is on: class, method, field
     * @param scan the scan in progress, gives the node and what other parsers exist in each layer
     * @return A collection of argument parsers to be registered to the scope
     */
    @NotNull
    @ApiStatus.AvailableSince("0.0.54")
    Collection<ParserResult> getArgumentParser(ParserSite site, ParserScan scan);

    /**
     * Represents a parser to be registered
     * @param parser parser to register
     * @param scope scope to register the parser to
     */
    record ParserResult(ArgumentParser<?> parser, Scope scope) {

    }

}
