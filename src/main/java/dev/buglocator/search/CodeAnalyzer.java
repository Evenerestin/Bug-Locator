package dev.buglocator.search;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.StopFilter;
import org.apache.lucene.analysis.core.FlattenGraphFilter;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.en.PorterStemFilter;
import org.apache.lucene.analysis.miscellaneous.WordDelimiterGraphFilter;
import org.apache.lucene.analysis.pattern.PatternTokenizer;
import java.util.regex.Pattern;

/**
 * Lets words in a report match names in code: {@code findByName} is indexed as "findbyname", "find", "by" and "name".
 */
class CodeAnalyzer extends Analyzer {
    private static final Pattern IDENTIFIER = Pattern.compile("[\\p{L}\\p{N}_$]+");

    @Override
    protected TokenStreamComponents createComponents(String field) {
        var source = new PatternTokenizer(IDENTIFIER, 0);
        int flags = WordDelimiterGraphFilter.GENERATE_WORD_PARTS
                | WordDelimiterGraphFilter.SPLIT_ON_CASE_CHANGE
                | WordDelimiterGraphFilter.PRESERVE_ORIGINAL;
        var parts = new FlattenGraphFilter(new WordDelimiterGraphFilter(source, flags, null));
        var words = new StopFilter(new LowerCaseFilter(parts), EnglishAnalyzer.getDefaultStopSet());
        return new TokenStreamComponents(source, new PorterStemFilter(words));
    }
}
