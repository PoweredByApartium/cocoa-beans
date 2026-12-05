package net.apartium.cocoabeans.commands;

import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.ResolutionContext;
import net.apartium.cocoabeans.commands.parsers.ResolvableArgumentParser;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

/**
 * Resolves the parsers of a single map, a parser that another parser depends on is resolved before it is handed out.
 * That way a resolved parser never holds a parser that is still unresolved, no matter the order of the map.
 */
/* package-private */ final class ParserResolver implements ResolutionContext {

    private final Map<String, ArgumentParser<?>> parsers;
    private final Function<String, @Nullable ArgumentParser<?>> lookup;

    /**
     * Keywords that are being resolved right now, in the order they depend on each other
     */
    private final Set<String> resolving = new LinkedHashSet<>();

    /**
     * @param parsers the parsers to resolve, resolved parsers are written back to it
     * @param lookup how to find a parser by keyword, has to find the parsers of the given map as well
     */
    /* package-private */ ParserResolver(Map<String, ArgumentParser<?>> parsers, Function<String, @Nullable ArgumentParser<?>> lookup) {
        this.parsers = parsers;
        this.lookup = lookup;
    }

    /**
     * Resolve every parser of the map
     * @throws IllegalArgumentException if a parser can't be resolved
     */
    /* package-private */ void resolveAll() {
        for (String keyword : List.copyOf(parsers.keySet()))
            resolve(keyword, parsers.get(keyword));
    }

    @Override
    public @Nullable ArgumentParser<?> getParserByKeyword(String keyword) {
        ArgumentParser<?> parser = lookup.apply(keyword);
        if (!isUnresolved(parser))
            return parser;

        if (parsers.get(keyword) != parser)
            throw new IllegalArgumentException("Parser '" + keyword + "' is not resolved and can't be resolved from here");

        return resolve(keyword, parser);
    }

    private ArgumentParser<?> resolve(String keyword, ArgumentParser<?> parser) {
        if (!(parser instanceof ResolvableArgumentParser<?> resolvable) || resolvable.isResolved())
            return parser;

        if (!resolving.add(keyword))
            throw new IllegalArgumentException("Parsers depend on each other: " + String.join(" -> ", resolving) + " -> " + keyword);

        try {
            ArgumentParser<?> resolved = resolvable.resolve(this);
            if (isUnresolved(resolved))
                throw new IllegalArgumentException("Parser '" + keyword + "' is still not resolved after it was resolved");

            parsers.put(keyword, resolved);
            return resolved;
        } finally {
            resolving.remove(keyword);
        }
    }

    private static boolean isUnresolved(ArgumentParser<?> parser) {
        return parser instanceof ResolvableArgumentParser<?> resolvable && !resolvable.isResolved();
    }

}
