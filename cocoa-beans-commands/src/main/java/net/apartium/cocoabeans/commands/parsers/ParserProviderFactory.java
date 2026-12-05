package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.*;
import java.util.*;

/**
 * @hidden
 */
@ApiStatus.Internal
public class ParserProviderFactory implements ParserFactory {

    @Override
    public @NotNull Collection<ParserResult> getArgumentParser(ParserSite site, ParserScan scan) {
        if (!(site.annotation() instanceof ParserProvider))
            return Collections.emptyList();

        if (!(site.element() instanceof Method method))
            return Collections.emptyList();

        ensuresFuncType(method);

        if (method.getParameterCount() != 0)
            throw new IllegalArgumentException("Method " + method + " must have no parameters");

        if (!Modifier.isPublic(method.getModifiers()))
            throw new IllegalArgumentException("Method " + method + " must be public");

        Object result = site.read(scan.node());

        if (result instanceof Collection<?> collection)
            return collection.stream()
                    .filter(o -> o instanceof ArgumentParser)
                    .map(ArgumentParser.class::cast)
                    .map(parser -> new ParserResult(parser, Scope.CLASS))
                    .toList();

        if (result instanceof ArgumentParser<?> parser)
            return List.of(new ParserResult(parser, Scope.CLASS));

        throw new IllegalArgumentException("Invalid return type for method " + method);
    }

    private void ensuresFuncType(Method method) {
        Class<?> returnType = method.getReturnType();
        if (ArgumentParser.class.isAssignableFrom(returnType))
            return;

        if (Collection.class.isAssignableFrom(returnType)) {
            Type collectionElementType = resolveCollectionElementType(
                    method.getGenericReturnType()
            );

            if (isArgumentParserType(collectionElementType))
                return;
        }

        throw new IllegalArgumentException(
                "Invalid return type for method " + method
                        + ". Expected ArgumentParser or Collection<? extends ArgumentParser<?>>"
        );
    }

    // TODO maybe to move to commons
    private @Nullable Type resolveCollectionElementType(Type type) {
        return resolveCollectionElementType(type, Map.of());
    }

    private @Nullable Type resolveCollectionElementType(
            Type type,
            Map<TypeVariable<?>, Type> bindings
    ) {
        if (type instanceof TypeVariable<?> variable) {
            Type binding = bindings.get(variable);
            if (binding != null && !binding.equals(variable))
                return resolveCollectionElementType(binding, bindings);

            for (Type bound : variable.getBounds()) {
                Type result = resolveCollectionElementType(bound, bindings);

                if (result != null)
                    return result;
            }

            return null;
        }

        Class<?> rawType;
        Map<TypeVariable<?>, Type> resolvedBindings = new HashMap<>(bindings);

        if (type instanceof ParameterizedType parameterizedType) {
            rawType = (Class<?>) parameterizedType.getRawType();

            TypeVariable<?>[] parameters = rawType.getTypeParameters();
            Type[] arguments = parameterizedType.getActualTypeArguments();

            for (int i = 0; i < parameters.length; i++) {
                Type argument = arguments[i];

                if (argument instanceof TypeVariable<?> variable)
                    argument = bindings.getOrDefault(variable, variable);

                resolvedBindings.put(parameters[i], argument);
            }
        } else if (type instanceof Class<?> clazz) {
            rawType = clazz;
        } else {
            return null;
        }

        if (rawType == Collection.class) {
            Type elementType = resolvedBindings.get(
                    Collection.class.getTypeParameters()[0]
            );

            if (elementType instanceof TypeVariable<?> variable)
                return resolvedBindings.getOrDefault(variable, variable);

            return elementType;
        }

        for (Type interfaceType : rawType.getGenericInterfaces()) {
            Type result = resolveCollectionElementType(
                    interfaceType, resolvedBindings
            );

            if (result != null)
                return result;
        }

        Type superclass = rawType.getGenericSuperclass();

        return superclass == null
                ? null
                : resolveCollectionElementType(superclass, resolvedBindings);
    }

    private boolean isArgumentParserType(Type type) {
        if (type instanceof Class<?> clazz)
            return ArgumentParser.class.isAssignableFrom(clazz);

        if (type instanceof ParameterizedType parameterizedType)
            return isArgumentParserType(parameterizedType.getRawType());

        if (type instanceof WildcardType wildcardType)
            return Arrays.stream(wildcardType.getUpperBounds())
                    .anyMatch(this::isArgumentParserType);

        return false;
    }

}
