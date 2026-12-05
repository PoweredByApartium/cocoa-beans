package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * A parser together with the layer it was found in
 * @param layer layer the parser was registered in
 * @param parser the parser
 * @param site the site that registered the parser during the current scan,
 *             null if it was not registered by this scan (for example a parser of a wider layer)
 */
@ApiStatus.AvailableSince("0.0.54")
public record LayeredParser(ParserLayer layer, ArgumentParser<?> parser, @Nullable ParserSite site) {

    /**
     * A parser that was not registered by the current scan
     * @param layer layer the parser was registered in
     * @param parser the parser
     */
    public LayeredParser(ParserLayer layer, ArgumentParser<?> parser) {
        this(layer, parser, null);
    }

    /**
     * Whether the parser was registered during the current scan by a member of the given class,
     * a layer can hold what the super classes registered as well
     * @param clazz class to check
     * @return true if the last site that registered the parser is declared by the given class
     */
    public boolean isRegisteredBy(Class<?> clazz) {
        return site != null && site.declaringClass() == clazz;
    }

}
