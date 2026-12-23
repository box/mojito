package com.box.l10n.mojito.rest.textunit;

public class TextUnitCheckBody {

  Long tmTextUnitId;
  String content;
  String targetLocale;

  public Long getTmTextUnitId() {
    return tmTextUnitId;
  }

  public void setTmTextUnitId(Long tmTextUnitId) {
    this.tmTextUnitId = tmTextUnitId;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public String getTargetLocale() {
    return targetLocale;
  }

  public void setTargetLocale(String targetLocale) {
    this.targetLocale = targetLocale;
  }
}
