package com.box.l10n.mojito.cli.command;

import static java.util.Optional.ofNullable;

import com.beust.jcommander.Parameter;
import com.beust.jcommander.Parameters;
import com.box.l10n.mojito.LocaleMappingHelper;
import com.box.l10n.mojito.apiclient.AssetClient;
import com.box.l10n.mojito.apiclient.exception.AssetNotFoundException;
import com.box.l10n.mojito.apiclient.model.AssetAssetSummary;
import com.box.l10n.mojito.apiclient.model.ImportLocalizedAssetBody;
import com.box.l10n.mojito.apiclient.model.LocaleRepository;
import com.box.l10n.mojito.apiclient.model.RepositoryLocaleRepository;
import com.box.l10n.mojito.apiclient.model.RepositoryRepository;
import com.box.l10n.mojito.cli.command.param.Param;
import com.box.l10n.mojito.cli.console.ConsoleWriter;
import com.box.l10n.mojito.cli.filefinder.FileMatch;
import com.box.l10n.mojito.cli.filefinder.file.FileType;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.fusesource.jansi.Ansi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * @author jaurambault
 */
@Component
@Scope("prototype")
@Parameters(
    commandNames = {"import"},
    commandDescription = "Import localized assets into the TMS")
public class ImportLocalizedAssetCommand extends Command {

  /** logger */
  static Logger logger = LoggerFactory.getLogger(ImportLocalizedAssetCommand.class);

  @Autowired ConsoleWriter consoleWriter;

  @Parameter(
      names = {Param.REPOSITORY_LONG, Param.REPOSITORY_SHORT},
      arity = 1,
      required = true,
      description = Param.REPOSITORY_DESCRIPTION)
  String repositoryParam;

  @Parameter(
      names = {Param.SOURCE_DIRECTORY_LONG, Param.SOURCE_DIRECTORY_SHORT},
      arity = 1,
      required = false,
      description = Param.SOURCE_DIRECTORY_DESCRIPTION)
  String sourceDirectoryParam;

  @Parameter(
      names = {Param.TARGET_DIRECTORY_LONG, Param.TARGET_DIRECTORY_SHORT},
      arity = 1,
      required = false,
      description = Param.TARGET_DIRECTORY_DESCRIPTION)
  String targetDirectoryParam;

  @Parameter(
      names = {Param.REPOSITORY_LOCALES_MAPPING_LONG, Param.REPOSITORY_LOCALES_MAPPING_SHORT},
      arity = 1,
      required = false,
      description = Param.REPOSITORY_LOCALES_MAPPING_DESCRIPTION)
  String localeMappingParam;

  @Parameter(
      names = {Param.FILE_TYPE_LONG, Param.FILE_TYPE_SHORT},
      variableArity = true,
      required = false,
      description = Param.FILE_TYPE_DESCRIPTION,
      converter = FileTypeConverter.class)
  List<FileType> fileTypes;

  @Parameter(
      names = {Param.FILTER_OPTIONS_LONG, Param.FILTER_OPTIONS_SHORT},
      variableArity = true,
      required = false,
      description = Param.FILTER_OPTIONS_DESCRIPTION)
  List<String> filterOptionsParam;

  @Parameter(
      names = {Param.SOURCE_LOCALE_LONG, Param.SOURCE_LOCALE_SHORT},
      arity = 1,
      required = false,
      description = Param.SOURCE_LOCALE_DESCRIPTION)
  String sourceLocale;

  @Parameter(
      names = {Param.SOURCE_REGEX_LONG, Param.SOURCE_REGEX_SHORT},
      arity = 1,
      required = false,
      description = Param.SOURCE_REGEX_DESCRIPTION)
  String sourcePathFilterRegex;

  @Parameter(
      names = {Param.DIR_PATH_INCLUDE_PATTERNS_LONG},
      variableArity = true,
      required = false,
      description = Param.DIR_PATH_INCLUDE_PATTERNS_DESCRIPTION)
  List<String> directoriesIncludePatterns = null;

  @Parameter(
      names = {Param.DIR_PATH_EXCLUDE_PATTERNS_LONG},
      variableArity = true,
      required = false,
      description = Param.DIR_PATH_EXCLUDE_PATTERNS_DESCRIPTION)
  List<String> directoriesExcludePatterns = null;

  @Parameter(
      names = {"--status-equal-target"},
      required = false,
      description =
          "Status of the imported translation when the target is the same as "
              + "the parent (SKIPPED for no import). Applies only to fully translated locales",
      converter = ImportLocalizedAssetBodyStatusForEqualTargetConverter.class)
  ImportLocalizedAssetBody.StatusForEqualTargetEnum statusForEqualTarget =
      ImportLocalizedAssetBody.StatusForEqualTargetEnum.APPROVED;

  static final int PARALLEL_IMPORTS = 10;

  @Parameter(
      names = {"--parallel"},
      required = false,
      description =
          "Run up to "
              + PARALLEL_IMPORTS
              + " imports at the same time. Parent locales are imported before their child "
              + "locales, so the result is the same as a sequential import.")
  Boolean isParallel = false;

  @Autowired AssetClient assetClient;

  @Autowired CommandHelper commandHelper;

  @Autowired LocaleMappingHelper localeMappingHelper;

  RepositoryRepository repository;

  CommandDirectories commandDirectories;

  /** Contains a map of locale for generating localized file a locales defined in the repository. */
  Map<String, String> inverseLocaleMapping;

  @Override
  public void execute() throws CommandException {

    consoleWriter
        .newLine()
        .a("Start importing localized files for repository: ")
        .fg(Ansi.Color.CYAN)
        .a(repositoryParam)
        .println(2);

    repository = commandHelper.findRepositoryByName(repositoryParam);
    commandDirectories = new CommandDirectories(sourceDirectoryParam, targetDirectoryParam);
    inverseLocaleMapping = localeMappingHelper.getInverseLocaleMapping(localeMappingParam);

    List<FileMatch> sourceFileMatches =
        commandHelper.getSourceFileMatches(
            commandDirectories,
            fileTypes,
            sourceLocale,
            sourcePathFilterRegex,
            directoriesIncludePatterns,
            directoriesExcludePatterns);

    if (isParallel) {
      importInParallel(sourceFileMatches);
    } else {
      for (FileMatch sourceFileMatch : sourceFileMatches) {
        for (LocaleRepository locale : getLocalesForImport()) {
          doImportFileMatch(sourceFileMatch, locale);
        }
      }
    }

    consoleWriter.fg(Ansi.Color.GREEN).newLine().a("Finished").println(2);
  }

  protected void doImportFileMatch(FileMatch fileMatch, LocaleRepository locale)
      throws CommandException {
    commandHelper.waitForPollableTask(sendImportRequest(fileMatch, locale));
  }

  Long sendImportRequest(FileMatch fileMatch, LocaleRepository locale) throws CommandException {
    try {
      logger.info("Importing for locale: {}", locale.getBcp47Tag());
      Path targetPath = getTargetPath(fileMatch, locale);

      consoleWriter
          .a(" - Importing file: ")
          .fg(Ansi.Color.MAGENTA)
          .a(targetPath.toString())
          .println();

      AssetAssetSummary assetByPathAndRepositoryId =
          assetClient.getAssetByPathAndRepositoryId(fileMatch.getSourcePath(), repository.getId());

      ImportLocalizedAssetBody importLocalizedAssetBody = new ImportLocalizedAssetBody();
      importLocalizedAssetBody.setContent(commandHelper.getFileContent(targetPath));
      importLocalizedAssetBody.setStatusForEqualTarget(statusForEqualTarget);
      importLocalizedAssetBody.setFilterConfigIdOverride(
          ofNullable(fileMatch.getFileType().getFilterConfigIdOverride())
              .map(
                  filterConfigIdOverride ->
                      ImportLocalizedAssetBody.FilterConfigIdOverrideEnum.fromValue(
                          filterConfigIdOverride.name()))
              .orElse(null));
      importLocalizedAssetBody.setFilterOptions(
          commandHelper.getFilterOptionsOrDefaults(fileMatch.getFileType(), filterOptionsParam));
      ImportLocalizedAssetBody importLocalizedAssetForContent =
          assetClient.importLocalizedAsset(
              importLocalizedAssetBody, assetByPathAndRepositoryId.getId(), locale.getId());

      return importLocalizedAssetForContent.getPollableTask().getId();
    } catch (AssetNotFoundException ex) {
      throw new CommandException(
          "No asset for file [" + fileMatch.getPath() + "] into repo [" + repositoryParam + "]",
          ex);
    }
  }

  void importInParallel(List<FileMatch> sourceFileMatches) throws CommandException {
    Map<LocaleRepository, LocaleRepository> parentLocales = getParentLocales();
    Map<LocaleImport, String> failedImports = new LinkedHashMap<>();

    for (List<LocaleRepository> localeLevel : getLocaleLevels(parentLocales)) {
      Deque<ImportJob> runningImports = new ArrayDeque<>();

      for (FileMatch sourceFileMatch : sourceFileMatches) {
        for (LocaleRepository locale : localeLevel) {
          LocaleImport localeImport = new LocaleImport(sourceFileMatch, locale);
          LocaleImport parentImport = new LocaleImport(sourceFileMatch, parentLocales.get(locale));

          if (failedImports.containsKey(parentImport)) {
            failedImports.put(localeImport, "skipped, the parent locale import failed");
            continue;
          }

          if (runningImports.size() == PARALLEL_IMPORTS) {
            waitForImport(runningImports.poll(), failedImports);
          }
          runningImports.add(
              new ImportJob(localeImport, sendImportRequest(sourceFileMatch, locale)));
        }
      }

      for (ImportJob importJob : runningImports) {
        waitForImport(importJob, failedImports);
      }
    }

    if (!failedImports.isEmpty()) {
      printFailedImports(failedImports);
      throw new CommandException(failedImports.size() + " import(s) failed or were skipped");
    }
  }

  void waitForImport(ImportJob importJob, Map<LocaleImport, String> failedImports) {
    try {
      commandHelper.waitForPollableTaskSilencedOutput(importJob.pollableTaskId());
    } catch (CommandException | RestClientException e) {
      failedImports.put(
          importJob.localeImport(), "import job " + importJob.pollableTaskId() + " failed");
    }
  }

  void printFailedImports(Map<LocaleImport, String> failedImports) throws CommandException {
    consoleWriter.newLine().fg(Ansi.Color.RED).a("Failed imports:").println();
    for (Map.Entry<LocaleImport, String> failedImport : failedImports.entrySet()) {
      LocaleImport localeImport = failedImport.getKey();
      consoleWriter
          .a(" - ")
          .a(getTargetPath(localeImport.fileMatch(), localeImport.locale()).toString())
          .a(": ")
          .a(failedImport.getValue())
          .println();
    }
  }

  record LocaleImport(FileMatch fileMatch, LocaleRepository locale) {}

  record ImportJob(LocaleImport localeImport, Long pollableTaskId) {}

  Map<LocaleRepository, LocaleRepository> getParentLocales() {
    Map<LocaleRepository, LocaleRepository> parentLocales = new HashMap<>();
    for (RepositoryLocaleRepository repositoryLocale : repository.getRepositoryLocales()) {
      RepositoryLocaleRepository parentLocale = repositoryLocale.getParentLocale();
      parentLocales.put(
          repositoryLocale.getLocale(), parentLocale == null ? null : parentLocale.getLocale());
    }
    return parentLocales;
  }

  List<List<LocaleRepository>> getLocaleLevels(
      Map<LocaleRepository, LocaleRepository> parentLocales) {
    Map<Integer, List<LocaleRepository>> localesByDepth = new TreeMap<>();
    for (LocaleRepository locale : getLocalesForImport()) {
      int depth = 0;
      LocaleRepository parentLocale = parentLocales.get(locale);
      while (parentLocale != null) {
        depth++;
        parentLocale = parentLocales.get(parentLocale);
      }
      localesByDepth.computeIfAbsent(depth, d -> new ArrayList<>()).add(locale);
    }

    return new ArrayList<>(localesByDepth.values());
  }

  public Collection<LocaleRepository> getLocalesForImport() {
    Collection<LocaleRepository> sortedRepositoryLocales =
        commandHelper.getSortedRepositoryLocales(repository).values();
    filterLocalesWithMapping(sortedRepositoryLocales);
    return sortedRepositoryLocales;
  }

  private void filterLocalesWithMapping(Collection<LocaleRepository> locales) {

    if (inverseLocaleMapping != null) {
      Iterator<LocaleRepository> iterator = locales.iterator();
      while (iterator.hasNext()) {
        LocaleRepository l = iterator.next();
        if (!inverseLocaleMapping.containsKey(l.getBcp47Tag())) {
          iterator.remove();
        }
      }
    }
  }

  private Path getTargetPath(FileMatch fileMatch, LocaleRepository locale) throws CommandException {

    String targetLocale;

    if (inverseLocaleMapping != null) {
      targetLocale = inverseLocaleMapping.get(locale.getBcp47Tag());
    } else {
      targetLocale = locale.getBcp47Tag();
    }

    logger.info("processing locale for import: {}", targetLocale);
    Path targetPath =
        commandDirectories.getTargetDirectoryPath().resolve(fileMatch.getTargetPath(targetLocale));

    return targetPath;
  }
}
