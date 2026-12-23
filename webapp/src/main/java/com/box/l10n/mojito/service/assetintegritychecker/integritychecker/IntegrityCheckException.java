package com.box.l10n.mojito.service.assetintegritychecker.integritychecker;

import com.box.l10n.mojito.entity.TMTextUnitVariantComment.Severity;

/**
 * Thrown if an integrity check failed
 *
 * @author aloison
 */
public class IntegrityCheckException extends RuntimeException {

  private final Severity severity;

  public IntegrityCheckException(String message) {
    this(Severity.ERROR, message);
  }

  protected IntegrityCheckException(Severity severity, String message) {
    super(message);
    this.severity = severity;
  }

  public IntegrityCheckException(String message, Throwable cause) {
    super(message, cause);
    this.severity = Severity.ERROR;
  }

  public Severity getSeverity() {
    return severity;
  }
}
