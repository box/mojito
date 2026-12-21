package com.box.l10n.mojito.service.assetintegritychecker.integritychecker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import com.box.l10n.mojito.entity.TMTextUnitVariantComment.Severity;
import com.google.common.collect.ImmutableMap;
import com.ibm.icu.text.MessageFormat;
import org.junit.Test;

public class MessageFormatIntegrityCheckerTest {

  @Test
  public void testCompilationCheckWorks() throws IntegrityCheckException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "{numFiles, plural, one{# There is one file} other{There are # files}}";
    String target = "{numFiles, plural, one{Il y a un fichier} other{Il y a # fichiers}}";

    checker.check(source, target);
  }

  @Test
  public void testCompilationCheckWorksWithMoreForms() throws IntegrityCheckException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "{numFiles, plural, one{# There is one file} other{There are # files}}";
    String target =
        "{numFiles, plural, zero{Il n'y a pas de fichier} one{Il y a un fichier} other{Il y a # fichiers}}";

    checker.check(source, target);
  }

  @Test
  public void testCompilationCheckFailsIfMissingBracket() throws IntegrityCheckException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "{numFiles, plural, one{# There is one file} other{There are # files}}";
    String target = "{numFiles, plural, one{Il y a un fichier} other{Il y a # fichiers}";

    try {
      checker.check(source, target);
      fail("MessageFormatIntegrityCheckerException must be thrown");
    } catch (MessageFormatIntegrityCheckerException e) {
      assertEquals(
          "Invalid pattern - Bad plural pattern syntax: [at pattern index 18] \" one{Il y a un fichi ...\"",
          e.getMessage());
    }
  }

  @Test
  public void testCompilationCheckFailsIfPluralElementGetsTranslated()
      throws IntegrityCheckException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "{numFiles, plural, one{# There is one file} other{There are # files}}";
    String target = "{numFiles, plural, un{Il y a un fichier} autre{Il y a # fichiers}}";

    try {
      checker.check(source, target);
      fail("Exception must be thrown");
    } catch (MessageFormatIntegrityCheckerException e) {
      assertEquals(
          "Invalid pattern - Missing 'other' keyword in plural pattern in \"{numFiles, plural, u ...\"",
          e.getMessage());
    }
  }

  @Test
  public void testNumberOfPlaceholder() throws MessageFormatIntegrityCheckerException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "At {1,time} on {1,date}, there was {2} on planet {0,number,integer}.";
    String target = "At {1,time} on {1,date}, there was {2} on planet {0,number,integer}.";

    checker.check(source, target);
  }

  @Test
  public void testWrongNumberOfPlaceholder() throws MessageFormatIntegrityCheckerException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "At {1,time} on {1,date}, there was {2} on planet {0,number,integer}.";
    String target = "At on {1,date}, there was {2} on planet {0,number,integer}.";

    try {
      checker.check(source, target);
      fail("Exception must be thrown");
    } catch (MessageFormatIntegrityCheckerException e) {
      assertEquals(
          "Target placeholder counts do not match source. Found: {0=1, 1=1, 2=1}, expected: {0=1, 1=2, 2=1}",
          e.getMessage());
    }
  }

  @Test
  public void testNamedParametersChanged() throws MessageFormatIntegrityCheckerException {

    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "{username} likes skydiving";
    String target = "{utilisateur} aime le saut en parachute";

    try {
      checker.check(source, target);
      fail("Exception must be thrown");
    } catch (MessageFormatIntegrityCheckerException e) {
      assertEquals(
          "Target placeholders do not match source. Found: [utilisateur], expected: [username]",
          e.getMessage());
    }
  }

  @Test
  public void testRepeatedNumberedPlaceholderChanged() {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();

    MessageFormatIntegrityCheckerException error =
        assertThrows(
            MessageFormatIntegrityCheckerException.class,
            () -> checker.check("{1} {1} {2}", "{1} {2} {2}"));

    assertEquals(Severity.ERROR, error.getSeverity());
    assertEquals(
        "Target placeholder counts do not match source. Found: {1=1, 2=2}, expected: {1=2, 2=1}",
        error.getMessage());
  }

  @Test
  public void testRepeatedNamedPlaceholderChanged() {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();

    assertThrows(
        MessageFormatIntegrityCheckerException.class,
        () -> checker.check("{sender} {recipient} {sender}", "{sender} {recipient} {recipient}"));
  }

  @Test
  public void testRepetitionChangesInOneDirectionAreWarnings() {
    assertSeverity(Severity.WARNING, "{name}", "{name} {name}");
    assertSeverity(Severity.WARNING, "{name} {name}", "{name}");
    assertSeverity(Severity.WARNING, "{a} {b}", "{a} {a} {b} {b}");
    assertSeverity(Severity.WARNING, "{a} {a} {b} {b}", "{a} {b}");
  }

  @Test
  public void testMissingNewAndRedistributedArgumentsAreErrors() {
    assertSeverity(Severity.ERROR, "{a} {b}", "{a}");
    assertSeverity(Severity.ERROR, "{a}", "{a} {b}");
    assertSeverity(Severity.ERROR, "{a} {a} {b}", "{a} {b} {b} {b}");
    assertSeverity(Severity.ERROR, "{a} {a} {b}", "{a} {a} {a}");
  }

  private void assertSeverity(Severity expected, String source, String target) {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    var failure =
        assertThrows(
            MessageFormatIntegrityCheckerException.class, () -> checker.check(source, target));
    assertEquals(expected, failure.getSeverity());
  }

  @Test
  public void testRepeatedPlaceholdersCanBeReordered() {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();

    checker.check("{date,date} {date,time} {user}", "{user} {date,time} {date,date}");
  }

  @Test
  public void testQuotedPlaceholdersDoNotAffectCounts() {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();

    checker.check("{a} {a} {b} '{a}'", "{a} {a} {b} '{b}'");
  }

  @Test
  public void testAdditionalPluralFormsDoNotAffectTopLevelCounts() {
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();

    checker.check(
        "{name} {name} {n, plural, other{{name}}}",
        "{name} {name} {n, plural, one{{name}} other{{name}}}");
  }

  @Test(expected = IntegrityCheckException.class)
  public void testQuoteCurlyEscaping() throws MessageFormatIntegrityCheckerException {
    // ' with character are rendered by if it is a special character like {, it will escape it ....
    MessageFormatIntegrityChecker checker = new MessageFormatIntegrityChecker();
    String source = "This is a \"{placeholder}\"";
    String target = "C'est un '{placeholder}'";
    checker.check(source, target);

    MessageFormat messageFormat = new MessageFormat(target);
    String format = messageFormat.format(ImmutableMap.of("placeholder", "stuff"));
    assertEquals("C'est un {placeholder}", format);
  }
}
