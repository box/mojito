package com.box.l10n.mojito.service.tm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class IcuPluralWarningTest {

  @Test
  public void listsAllMissingCategoriesInOneWarning() {
    assertEquals(
        List.of(new IcuPluralWarning("count", List.of("few", "many", "one"))),
        IcuPluralWarning.find("{count, plural, other {# файлов}}", "ru-RU"));
  }

  @Test
  public void keepsSelectorsSeparateForEachArgument() {
    String content =
        "{files, plural, one {# dosya} other {# dosya}} {folders, plural, other {# klasör}}";

    assertEquals(
        List.of(new IcuPluralWarning("folders", List.of("one"))),
        IcuPluralWarning.find(content, "tr-TR"));
  }

  @Test
  public void nestedSelectorsDoNotCountTowardsTheOuterPlural() {
    String content =
        "{folders, plural, other {# klasör, {files, plural, one {# dosya} other {# dosya}}}}";

    assertEquals(
        List.of(new IcuPluralWarning("folders", List.of("one"))),
        IcuPluralWarning.find(content, "tr-TR"));
  }

  @Test
  public void checksPluralsInsideSelectBranches() {
    String content = "{type, select, other {{count, plural, other {# dosya}}}}";

    assertEquals(
        List.of(new IcuPluralWarning("count", List.of("one"))),
        IcuPluralWarning.find(content, "tr"));
  }

  @Test
  public void ignoresQuotedTextAndUnsupportedArguments() {
    for (String content :
        List.of(
            "'{count, plural, other {# dosya}}'",
            "{type, select, other {dosya}}",
            "{count, selectordinal, other {#}}",
            "{count, plural, =1 {bir dosya} other {# dosya}}",
            "{count, plural, offset:1 other {# dosya}}")) {
      assertTrue(content, IcuPluralWarning.find(content, "tr-TR").isEmpty());
    }
  }

  @Test
  public void usesEnglishPluralRulesForMojitoShortLocaleTag() {
    assertEquals(
        List.of(new IcuPluralWarning("count", List.of("one"))),
        IcuPluralWarning.find("{count, plural, other {# files}}", "en-GB-alt-short"));
  }

  @Test
  public void usesValidLanguagePrefixWhenTheSuffixIsMalformed() {
    assertEquals(
        List.of(new IcuPluralWarning("count", List.of("one"))),
        IcuPluralWarning.find("{count, plural, other {# dosya}}", "tr-!"));
  }

  @Test
  public void skipsMissingOrBlankLocaleTags() {
    String content = "{count, plural, other {# files}}";
    assertTrue(IcuPluralWarning.find(content, null).isEmpty());
    assertTrue(IcuPluralWarning.find(content, "").isEmpty());
    assertTrue(IcuPluralWarning.find(content, "  ").isEmpty());
  }
}
