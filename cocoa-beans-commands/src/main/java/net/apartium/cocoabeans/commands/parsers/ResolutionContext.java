package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

/**
 * What a {@link ResolvableArgumentParser} can look up while it is being resolved
 */
@ApiStatus.AvailableSince("0.0.54")
public interface ResolutionContext {

    /**
     * Find a parser by keyword, the one in the narrowest layer
     * @param keyword parser keyword
     * @return parser or null if there is none
     */
    @Nullable ArgumentParser<?> getParserByKeyword(String keyword);

}
