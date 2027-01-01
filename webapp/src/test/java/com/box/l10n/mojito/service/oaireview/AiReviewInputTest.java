package com.box.l10n.mojito.service.oaireview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.box.l10n.mojito.rest.textunit.AiReviewType;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.MessageFormatDoubleBracesIntegrityChecker;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.MessageFormatIntegrityChecker;
import com.box.l10n.mojito.service.oaireview.AiReviewService.AiReviewTextUnitVariantInput;
import com.box.l10n.mojito.service.tm.search.TextUnitDTO;
import java.util.List;
import org.junit.Test;

public class AiReviewInputTest {
  private final List<MessageFormatIntegrityChecker> checkers =
      List.of(new MessageFormatIntegrityChecker());

  @Test
  public void reorderedArgumentsAreAdvisory() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{sender} invited {recipient}.");
    unit.setTarget("{recipient} was invited by {sender}.");
    unit.setIncludedInLocalizedFile(false);

    var target = AiReviewTextUnitVariantInput.from(unit, checkers).existingTarget();

    assertTrue(target.placeholdersReordered());
    assertFalse(target.hasBrokenPlaceholders());
    assertNull(target.placeholderError());
  }

  @Test
  public void onlyReorderedArgumentsGetRoleAnalysis() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{sender} invited {recipient}.");
    unit.setTarget("{recipient}, {sender} tarafından davet edildi.");

    String prompt = AiReviewType.ALL.getPrompt();
    assertEquals(
        prompt + AiReviewType.REORDERED_PLACEHOLDERS,
        AiReviewTextUnitVariantInput.from(unit, checkers).reviewPrompt(prompt));
    assertEquals(prompt, AiReviewTextUnitVariantInput.from(unit, List.of()).reviewPrompt(prompt));

    unit.setTarget("{sender}, {recipient} tarafından davet edildi.");
    assertEquals(prompt, AiReviewTextUnitVariantInput.from(unit, checkers).reviewPrompt(prompt));

    unit.setTarget("{sender} davet etti.");
    assertEquals(prompt, AiReviewTextUnitVariantInput.from(unit, checkers).reviewPrompt(prompt));
  }

  @Test
  public void reorderingInsideAPluralDoesNotChangeTopLevelOrder() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{count, plural, one {{buyer} bought {item}} other {# items}}");
    unit.setTarget("{count, plural, one {{item} bought {buyer}} other {# items}}");

    var target = AiReviewTextUnitVariantInput.from(unit, checkers).existingTarget();

    assertFalse(target.placeholdersReordered());
    assertFalse(target.hasBrokenPlaceholders());
    assertNull(target.placeholderError());
  }

  @Test
  public void includedTranslationCanStillHaveBrokenPlaceholders() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{a} {a} {b}");
    unit.setTarget("{a} {b} {b}");
    unit.setIncludedInLocalizedFile(true);

    var target = AiReviewTextUnitVariantInput.from(unit, checkers).existingTarget();

    assertFalse(target.placeholdersReordered());
    assertTrue(target.hasBrokenPlaceholders());
    assertTrue(target.placeholderError().contains("placeholder counts"));
  }

  @Test
  public void unconfiguredAssetsKeepExistingBehavior() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("Unmatched {");
    unit.setTarget("Unmatched }");
    unit.setIncludedInLocalizedFile(false);

    var target = AiReviewTextUnitVariantInput.from(unit, List.of()).existingTarget();

    assertFalse(target.placeholdersReordered());
    assertTrue(target.hasBrokenPlaceholders());
    assertNull(target.placeholderError());
  }

  @Test
  public void doubleBracesUseTheConfiguredChecker() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{{sender}} invited {{recipient}}.");
    unit.setTarget("{{recipient}}, {{sender}} tarafından davet edildi.");

    var target =
        AiReviewTextUnitVariantInput.from(
                unit, List.of(new MessageFormatDoubleBracesIntegrityChecker()))
            .existingTarget();

    assertTrue(target.placeholdersReordered());
    assertNull(target.placeholderError());
  }

  @Test
  public void quotedArgumentsAndPluralBranchesDoNotChangeOrder() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("'{x}' {n, plural, one {{item}} other {{items}}} {name}");
    unit.setTarget("'{y}' {n, plural, other {{items}}} {name}");

    var target = AiReviewTextUnitVariantInput.from(unit, checkers).existingTarget();

    assertFalse(target.placeholdersReordered());
    assertNull(target.placeholderError());
  }

  @Test
  public void missingArgumentsReportTheCheckerFailure() {
    TextUnitDTO unit = new TextUnitDTO();
    unit.setSource("{sender} invited {recipient}.");
    unit.setTarget("{sender} invited someone.");

    var target = AiReviewTextUnitVariantInput.from(unit, checkers).existingTarget();

    assertTrue(target.hasBrokenPlaceholders());
    assertFalse(target.placeholdersReordered());
    assertTrue(target.placeholderError().contains("Number of top level placeholders"));
  }

  @Test
  public void reviewModelRemainsConfigurable() {
    var config = new AiReviewConfigurationProperties();
    assertEquals("gpt-6-luna", config.getModelName());

    config.setModelName("gpt-4.1");
    assertEquals("gpt-4.1", config.getModelName());
  }
}
