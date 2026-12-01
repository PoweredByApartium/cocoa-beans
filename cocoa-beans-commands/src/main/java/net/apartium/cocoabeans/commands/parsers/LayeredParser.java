package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

/**
 * A parser together with the layer it was found in
 * @param layer layer the parser was registered in
 * @param parser the parser
 */
@ApiStatus.AvailableSince("0.0.54")
public record LayeredParser(ParserLayer layer, ArgumentParser<?> parser) {

}
