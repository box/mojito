package com.box.l10n.mojito.service.tm;

import static org.slf4j.LoggerFactory.getLogger;

import com.box.l10n.mojito.entity.Asset;
import com.box.l10n.mojito.entity.TMTextUnit;
import com.box.l10n.mojito.service.asset.AssetRepository;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.IntegrityCheckException;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.IntegrityCheckerFactory;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.MessageFormatIntegrityChecker;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.PluralIntegrityCheckerRelaxer;
import com.box.l10n.mojito.service.assetintegritychecker.integritychecker.TextUnitIntegrityChecker;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * @author wyau
 */
@Component
public class TMTextUnitIntegrityCheckService {
  /** logger */
  static Logger logger = getLogger(TMTextUnitIntegrityCheckService.class);

  @Value("${l10n.workbench.warn-on-missing-plural-forms:false}")
  boolean warnOnMissingPluralForms;

  @Autowired IntegrityCheckerFactory integrityCheckerFactory;

  @Autowired AssetRepository assetRepository;

  @Autowired TMTextUnitRepository tmTextUnitRepository;

  @Autowired PluralIntegrityCheckerRelaxer pluralIntegrityCheckerRelaxer;

  public List<MessageFormatIntegrityChecker> getMessageFormatCheckers(Long assetId) {
    if (assetId == null) {
      return List.of();
    }
    return assetRepository.findById(assetId).stream()
        .flatMap(asset -> integrityCheckerFactory.getTextUnitCheckers(asset).stream())
        .filter(MessageFormatIntegrityChecker.class::isInstance)
        .map(MessageFormatIntegrityChecker.class::cast)
        .toList();
  }

  /**
   * Checks the integrity of the content given the {@link com.box.l10n.mojito.entity.TMTextUnit#id}
   *
   * @throws IntegrityCheckException
   */
  public void checkTMTextUnitIntegrity(Long tmTextUnitId, String contentToCheck)
      throws IntegrityCheckException {
    checkTMTextUnitIntegrity(tmTextUnitId, contentToCheck, null);
  }

  public List<IcuPluralWarning> checkTMTextUnitIntegrity(
      Long tmTextUnitId, String contentToCheck, String targetLocale)
      throws IntegrityCheckException {
    logger.debug("Checking Integrity of the TMTextUnit");

    TMTextUnit tmTextUnit = tmTextUnitRepository.findById(tmTextUnitId).orElse(null);
    Asset asset = tmTextUnit.getAsset();

    Set<TextUnitIntegrityChecker> textUnitCheckers =
        integrityCheckerFactory.getTextUnitCheckers(asset);

    if (textUnitCheckers.isEmpty()) {
      logger.debug("No designated checker for this asset.  Nothing to do");
    } else {
      for (TextUnitIntegrityChecker textUnitChecker : textUnitCheckers) {
        try {
          textUnitChecker.check(tmTextUnit.getContent(), contentToCheck);
        } catch (IntegrityCheckException e) {
          if (tmTextUnit.getPluralForm() != null
              && pluralIntegrityCheckerRelaxer.shouldRelaxIntegrityCheck(
                  tmTextUnit.getContent(),
                  contentToCheck,
                  tmTextUnit.getPluralForm().getName(),
                  textUnitChecker)) {
            logger.debug(
                "Relaxing the check for plural string with form: {}",
                tmTextUnit.getPluralForm().getName());
          } else {
            throw e;
          }
        }
      }
    }

    // Double-brace checkers normalize the text internally. The warning parser sees the raw target.
    if (warnOnMissingPluralForms
        && textUnitCheckers.stream()
            .anyMatch(checker -> checker.getClass() == MessageFormatIntegrityChecker.class)) {
      return IcuPluralWarning.find(contentToCheck, targetLocale);
    }
    return List.of();
  }
}
