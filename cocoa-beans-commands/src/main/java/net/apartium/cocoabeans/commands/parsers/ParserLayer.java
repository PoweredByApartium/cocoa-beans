package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

/**
 * Layers a parser can live in, ordered from the narrowest (highest precedence) to the widest.
 * A narrower layer always wins over a wider one on lookup.
 */
@ApiStatus.AvailableSince("0.0.54")
public enum ParserLayer {

    /**
     * Parsers declared on a sub command method (or a parser variant method)
     */
    METHOD,

    /**
     * Parsers declared on the command class: class annotations, class methods and fields
     */
    CLASS,

    /**
     * Parsers registered on the command manager
     */
    MANAGER

}
