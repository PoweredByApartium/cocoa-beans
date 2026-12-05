package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * @hidden
 */
@ApiStatus.Internal
/* package-private */ final class ParserLayersImpl implements ParserLayers {

    private final ParserLayer currentLayer;
    private final List<LayeredParser> parsers;

    ParserLayersImpl(ParserLayer currentLayer, List<LayeredParser> parsers) {
        this.currentLayer = currentLayer;
        this.parsers = parsers.stream()
                .sorted(Comparator.comparing(LayeredParser::layer))
                .toList();
    }

    @Override
    public ParserLayer currentLayer() {
        return currentLayer;
    }

    @Override
    public Stream<LayeredParser> stream() {
        return parsers.stream();
    }

    @Override
    public Optional<LayeredParser> first() {
        return parsers.stream().findFirst();
    }

    @Override
    public Optional<LayeredParser> first(ParserLayer layer) {
        return parsers.stream()
                .filter(parser -> parser.layer() == layer)
                .findFirst();
    }

    @Override
    public Stream<LayeredParser> outer() {
        return parsers.stream()
                .filter(parser -> parser.layer().compareTo(currentLayer) > 0);
    }

    @Override
    public boolean isEmpty() {
        return parsers.isEmpty();
    }

}
