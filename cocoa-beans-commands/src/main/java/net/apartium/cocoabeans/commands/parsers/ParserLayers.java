package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Immutable snapshot of every parser registered under one keyword, one entry per layer.
 * Entries are ordered from the narrowest layer to the widest.
 * @see ParserLayer
 */
@ApiStatus.AvailableSince("0.0.54")
public interface ParserLayers {

    /**
     * Create a snapshot
     * @param currentLayer the layer that is currently being built
     * @param parsers found parsers, at most one per layer
     * @return snapshot, sorted narrowest layer first
     */
    static ParserLayers of(ParserLayer currentLayer, List<LayeredParser> parsers) {
        return new ParserLayersImpl(currentLayer, parsers);
    }

    /**
     * The layer that is currently being built (where {@link #current()} and {@link #outer()} are relative to)
     * @return current layer
     */
    ParserLayer currentLayer();

    /**
     * All parsers, narrowest layer first
     * @return stream of parsers
     */
    Stream<LayeredParser> stream();

    /**
     * The winning parser, the one in the narrowest layer
     * @return narrowest parser, empty if there are none
     */
    Optional<LayeredParser> first();

    /**
     * The parser in a specific layer
     * @param layer layer to look in
     * @return the parser of that layer, empty if there is none
     */
    Optional<LayeredParser> first(ParserLayer layer);

    /**
     * What the current scan has already registered under this keyword, for example from a sibling field
     * @return parser in the current layer, empty if there is none
     */
    default Optional<LayeredParser> current() {
        return first(currentLayer());
    }

    /**
     * Parsers in layers wider than the current one, narrowest first
     * @return stream of parsers
     */
    Stream<LayeredParser> outer();

    /**
     * Whether no layer has a parser for this keyword
     * @return true if empty
     */
    boolean isEmpty();

}
