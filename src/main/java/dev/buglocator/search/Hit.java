package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;

/** Scores are only comparable within one result list. */
public record Hit(CodeChunk chunk, double score) {}
