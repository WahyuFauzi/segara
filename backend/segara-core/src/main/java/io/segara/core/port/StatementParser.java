package io.segara.core.port;

/**
 * Inbound port for external statement formats. The MVP adapter parses the
 * canonical CSV layout; MT940 can be added behind the same seam later.
 */
@FunctionalInterface
public interface StatementParser {

    ParsedStatement parse(byte[] content);
}
