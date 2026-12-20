package com.box.l10n.mojito.service.tm;

import com.ibm.icu.text.MessagePattern.ArgType;
import com.ibm.icu.text.MessagePatternUtil;
import com.ibm.icu.text.MessagePatternUtil.ArgNode;
import com.ibm.icu.text.MessagePatternUtil.MessageNode;
import com.ibm.icu.text.MessagePatternUtil.VariantNode;
import com.ibm.icu.text.PluralRules;
import com.ibm.icu.util.IllformedLocaleException;
import com.ibm.icu.util.ULocale;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public record IcuPluralWarning(String argument, List<String> missingCategories) {

  static List<IcuPluralWarning> find(String content, String targetLocale) {
    if (targetLocale == null || targetLocale.isBlank() || !content.contains("{")) {
      return List.of();
    }

    ULocale locale;
    try {
      locale = new ULocale.Builder().setLanguageTag(targetLocale).build();
    } catch (IllformedLocaleException e) {
      return List.of();
    }

    Set<String> categories = PluralRules.forLocale(locale).getKeywords();
    List<IcuPluralWarning> warnings = new ArrayList<>();
    collect(MessagePatternUtil.buildMessageNode(content), categories, warnings);
    return warnings;
  }

  private static void collect(
      MessageNode message, Set<String> categories, List<IcuPluralWarning> warnings) {
    for (var node : message.getContents()) {
      if (!(node instanceof ArgNode argument) || argument.getComplexStyle() == null) {
        continue;
      }

      var style = argument.getComplexStyle();
      List<VariantNode> variants = style.getVariants();
      if (argument.getArgType() == ArgType.PLURAL
          && !style.hasExplicitOffset()
          && variants.stream().noneMatch(VariantNode::isSelectorNumeric)) {
        Set<String> missing = new TreeSet<>(categories);
        for (VariantNode variant : variants) {
          missing.remove(variant.getSelector());
        }
        if (!missing.isEmpty()) {
          warnings.add(new IcuPluralWarning(argument.getName(), List.copyOf(missing)));
        }
      }

      for (VariantNode variant : variants) {
        collect(variant.getMessage(), categories, warnings);
      }
    }
  }
}
