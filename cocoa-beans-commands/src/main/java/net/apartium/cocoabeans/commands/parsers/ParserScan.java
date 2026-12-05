package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.commands.GenericNode;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * One scan of a class or a method for parsers. Mutable: parsers are registered into it as they are found,
 * so a factory can see what was registered before it, for example by a sibling field.
 * @see ParserSite
 * @see ParserLayer
 */
@ApiStatus.AvailableSince("0.0.54")
public interface ParserScan {

    /**
     * The node of the command / compound parser that is scanned
     * @return node
     */
    GenericNode node();

    /**
     * The layer that is currently being built, parsers registered through {@link #register(ArgumentParser)} land here
     * @return current layer
     */
    ParserLayer currentLayer();

    /**
     * Find a parser by keyword in every layer, so the caller can decide which one to use
     * @param keyword parser keyword
     * @return snapshot of the layers that have this keyword, includes parsers registered earlier in this scan
     */
    ParserLayers getParsers(String keyword);

    /**
     * Register a parser in the current layer right away, so later elements of the same scan can see it.
     * Replaces a parser with the same keyword in the current layer, so the last registration wins.
     * @param parser parser to register
     */
    default void register(ArgumentParser<?> parser) {
        register(parser, null);
    }

    /**
     * Register a parser in the current layer right away, and remember which site it came from,
     * so later elements of the same scan can tell who registered it through {@link LayeredParser#site()}.
     * Replaces a parser with the same keyword in the current layer, so the last registration wins.
     * @param parser parser to register
     * @param site the site the parser was created for, null if there is none
     */
    void register(ArgumentParser<?> parser, @Nullable ParserSite site);

    /**
     * Find the winning parser by keyword, the one in the narrowest layer
     * @param keyword parser keyword
     * @return parser or null if there is none
     */
    default ArgumentParser<?> getParserByKeyword(String keyword) {
        return getParsers(keyword).first()
                .map(LayeredParser::parser)
                .orElse(null);
    }

}
