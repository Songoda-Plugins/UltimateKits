package com.songoda.ultimatekits.crate;

/**
 * What a crate item carries: the kit it holds and the definition it was made from.
 */
public record CrateTag(String kitKey, String definitionName) {
}
