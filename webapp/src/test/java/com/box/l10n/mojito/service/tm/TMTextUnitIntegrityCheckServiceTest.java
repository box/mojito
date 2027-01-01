package com.box.l10n.mojito.service.tm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.box.l10n.mojito.entity.Asset;
import com.box.l10n.mojito.entity.TMTextUnit;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.IntegrityCheckException;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.IntegrityCheckerFactory;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.MessageFormatDoubleBracesIntegrityChecker;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.MessageFormatIntegrityChecker;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.TextUnitIntegrityChecker;
import com.google.common.collect.Sets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.MockitoJUnitRunner;

/**
 * @author wyau
 */
@RunWith(MockitoJUnitRunner.class)
public class TMTextUnitIntegrityCheckServiceTest {

  @InjectMocks TMTextUnitIntegrityCheckService integrityCheckService;

  @Mock IntegrityCheckerFactory integrityCheckerFactory;

  @Mock TMTextUnitRepository tmTextUnitRepository;

  @Test
  public void testCheckTMTextUnitIntegrityWillRunThroughIfAssetHasNoIntegrityChecker() {
    Asset asset = Mockito.mock(Asset.class);
    TMTextUnit tmTextUnit = Mockito.mock(TMTextUnit.class);

    Mockito.when(tmTextUnit.getAsset()).thenReturn(asset);
    Mockito.when(tmTextUnitRepository.findById(Mockito.anyLong()))
        .thenReturn(Optional.of(tmTextUnit));
    Mockito.when(integrityCheckerFactory.getTextUnitCheckers(asset))
        .thenReturn(new HashSet<TextUnitIntegrityChecker>());

    integrityCheckService.checkTMTextUnitIntegrity(1L, "string to check");

    Mockito.verify(integrityCheckerFactory, Mockito.times(1)).getTextUnitCheckers(asset);
  }

  @Test
  public void testCheckTMTextUnitIntegrityWillRunThroughAndCheck() {
    Asset asset = Mockito.mock(Asset.class);
    TMTextUnit tmTextUnit = Mockito.mock(TMTextUnit.class);
    Mockito.when(tmTextUnit.getContent()).thenReturn("some content");
    TextUnitIntegrityChecker checker = Mockito.mock(TextUnitIntegrityChecker.class);

    Mockito.when(tmTextUnit.getAsset()).thenReturn(asset);
    Mockito.when(tmTextUnitRepository.findById(Mockito.anyLong()))
        .thenReturn(Optional.of(tmTextUnit));
    Mockito.when(integrityCheckerFactory.getTextUnitCheckers(asset))
        .thenReturn(Sets.newHashSet(checker));

    integrityCheckService.checkTMTextUnitIntegrity(1L, "string to check");

    Mockito.verify(checker, Mockito.times(1)).check(Mockito.anyString(), Mockito.anyString());
  }

  @Test(expected = IntegrityCheckException.class)
  public void testCheckTMTextUnitIntegrityWillThrowWhenCheckFails() {
    Asset asset = Mockito.mock(Asset.class);
    TMTextUnit tmTextUnit = Mockito.mock(TMTextUnit.class);
    Mockito.when(tmTextUnit.getContent()).thenReturn("some content");
    TextUnitIntegrityChecker checker = Mockito.mock(TextUnitIntegrityChecker.class);

    Mockito.when(tmTextUnit.getAsset()).thenReturn(asset);
    Mockito.when(tmTextUnitRepository.findById(Mockito.anyLong()))
        .thenReturn(Optional.of(tmTextUnit));
    Mockito.when(integrityCheckerFactory.getTextUnitCheckers(asset))
        .thenReturn(Sets.newHashSet(checker));
    Mockito.doThrow(new IntegrityCheckException("bad"))
        .when(checker)
        .check(Mockito.anyString(), Mockito.anyString());

    integrityCheckService.checkTMTextUnitIntegrity(1L, "string to check");

    Mockito.verify(checker, Mockito.times(1)).check(Mockito.anyString(), Mockito.anyString());
  }

  private static final String TARGET = "{name} {count, plural, other {# dosya}} yükledi.";

  private TMTextUnit configureCheckers(TextUnitIntegrityChecker... checkers) {
    Asset asset = new Asset();
    TMTextUnit unit = new TMTextUnit();
    unit.setAsset(asset);
    unit.setContent("{name} uploaded {count, plural, one {# file} other {# files}}.");
    Mockito.when(tmTextUnitRepository.findById(1L)).thenReturn(Optional.of(unit));
    Mockito.when(integrityCheckerFactory.getTextUnitCheckers(asset)).thenReturn(Set.of(checkers));
    return unit;
  }

  @Test
  public void warnsOnlyWhenEnabledWithATargetLocale() {
    configureCheckers(new MessageFormatIntegrityChecker());
    assertTrue(integrityCheckService.checkTMTextUnitIntegrity(1L, TARGET, "tr-TR").isEmpty());

    integrityCheckService.warnOnMissingPluralForms = true;
    assertTrue(integrityCheckService.checkTMTextUnitIntegrity(1L, TARGET, null).isEmpty());
    assertEquals(
        List.of(new IcuPluralWarning("count", List.of("one"))),
        integrityCheckService.checkTMTextUnitIntegrity(1L, TARGET, "tr-TR"));
    assertTrue(
        integrityCheckService
            .checkTMTextUnitIntegrity(
                1L, "{name} {count, plural, one {# dosya} other {# dosya}} yükledi.", "tr-TR")
            .isEmpty());
  }

  @Test
  public void skipsPluralWarningsForDoubleBraces() {
    TMTextUnit unit = configureCheckers(new MessageFormatDoubleBracesIntegrityChecker());
    unit.setContent("{{count, plural, one{{# file}} other{{# files}}}}");
    integrityCheckService.warnOnMissingPluralForms = true;

    assertTrue(
        integrityCheckService
            .checkTMTextUnitIntegrity(1L, "{{count, plural, other{{# dosya}}}}", "tr-TR")
            .isEmpty());
  }

  @Test
  public void skipsAssetsWithoutMessageFormatChecker() {
    configureCheckers();
    integrityCheckService.warnOnMissingPluralForms = true;
    assertTrue(integrityCheckService.checkTMTextUnitIntegrity(1L, TARGET, "tr-TR").isEmpty());
  }

  @Test(expected = IntegrityCheckException.class)
  public void stillRejectsMissingOther() {
    configureCheckers(new MessageFormatIntegrityChecker());
    integrityCheckService.warnOnMissingPluralForms = true;
    integrityCheckService.checkTMTextUnitIntegrity(
        1L, "{name} {count, plural, one {# dosya}} yükledi.", "tr-TR");
  }
}
