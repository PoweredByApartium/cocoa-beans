package net.apartium.cocoabeans.commands;

import net.apartium.cocoabeans.commands.parsers.*;
import org.jetbrains.annotations.ApiStatus;

import java.util.*;

/**
 * @hidden
 */
@ApiStatus.Internal
public class ParserScanImpl implements ParserScan {

    private final GenericNode node;
    private final ParserLayer currentLayer;
    private final Map<ParserLayer, Map<String, ArgumentParser<?>>> layers;

    /**
     * Which site registered each parser of the current layer during this scan
     */
    private final Map<ArgumentParser<?>, ParserSite> sites = new IdentityHashMap<>();

    /**
     * @param node command node
     * @param currentLayer the layer being built, its map must be present in layers and is written to directly
     * @param layers parsers of each layer, read only except for the current layer
     */
    public ParserScanImpl(GenericNode node, ParserLayer currentLayer, Map<ParserLayer, Map<String, ArgumentParser<?>>> layers) {
        if (!layers.containsKey(currentLayer))
            throw new IllegalArgumentException("Current layer " + currentLayer + " is missing from layers");

        this.node = node;
        this.currentLayer = currentLayer;
        this.layers = layers;
    }

    /**
     * Create a layer's map from the given maps, the order of the arguments does not matter
     * @param entries layer to its parsers
     * @return layers map
     */
    @SafeVarargs
    public static Map<ParserLayer, Map<String, ArgumentParser<?>>> layers(Map.Entry<ParserLayer, Map<String, ArgumentParser<?>>>... entries) {
        Map<ParserLayer, Map<String, ArgumentParser<?>>> result = new EnumMap<>(ParserLayer.class);
        for (Map.Entry<ParserLayer, Map<String, ArgumentParser<?>>> entry : entries)
            result.put(entry.getKey(), entry.getValue());

        return result;
    }

    public static Map.Entry<ParserLayer, Map<String, ArgumentParser<?>>> layer(ParserLayer layer, Map<String, ArgumentParser<?>> parsers) {
        return Map.entry(layer, parsers);
    }

    @Override
    public GenericNode node() {
        return node;
    }

    @Override
    public ParserLayer currentLayer() {
        return currentLayer;
    }

    @Override
    public ParserLayers getParsers(String keyword) {
        List<LayeredParser> found = new ArrayList<>(layers.size());

        for (Map.Entry<ParserLayer, Map<String, ArgumentParser<?>>> entry : layers.entrySet()) {
            ArgumentParser<?> parser = entry.getValue().get(keyword);
            if (parser != null)
                found.add(new LayeredParser(entry.getKey(), parser, entry.getKey() == currentLayer ? sites.get(parser) : null));
        }

        return ParserLayers.of(currentLayer, found);
    }

    @Override
    public void register(ArgumentParser<?> parser, ParserSite site) {
        ArgumentParser<?> replaced = layers.computeIfAbsent(currentLayer, k -> new HashMap<>()).put(parser.getKeyword(), parser);

        sites.remove(replaced);
        if (site != null)
            sites.put(parser, site);
    }

    public void resolveParsers() {
        layers.get(currentLayer).replaceAll((keyword, parser) ->
                parser instanceof ResolvableArgumentParser<?> resolvable && !resolvable.isResolved()
                        ? resolvable.resolve(this::getParserByKeyword)
                        : parser
        );
    }

}
