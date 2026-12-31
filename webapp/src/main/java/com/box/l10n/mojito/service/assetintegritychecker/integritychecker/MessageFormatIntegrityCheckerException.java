package com.box.l10n.mojito.service.assetintegritychecker.integritychecker;

import com.box.l10n.mojito.entity.TMTextUnitVariantComment.Severity;

/**
 * @author jaurambault
 */
public class MessageFormatIntegrityCheckerException extends IntegrityCheckException {

  static MessageFormatIntegrityCheckerException repetitionWarning(String message) {
    return new MessageFormatIntegrityCheckerException(Severity.WARNING, message);
  }

  private MessageFormatIntegrityCheckerException(Severity severity, String message) {
    super(severity, message);
  }

  public MessageFormatIntegrityCheckerException(String message) {
    super(message);
  }

  public MessageFormatIntegrityCheckerException(String message, Throwable cause) {
    super(message, cause);
  }
}
