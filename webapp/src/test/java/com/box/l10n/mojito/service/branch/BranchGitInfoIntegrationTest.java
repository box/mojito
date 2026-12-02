package com.box.l10n.mojito.service.branch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.box.l10n.mojito.entity.Asset;
import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.entity.BranchGitInfo;
import com.box.l10n.mojito.entity.Repository;
import com.box.l10n.mojito.service.asset.AssetService;
import com.box.l10n.mojito.service.assetExtraction.ServiceTestBase;
import com.box.l10n.mojito.service.gitblame.GitBlameService;
import com.box.l10n.mojito.service.gitblame.GitBlameWithUsage;
import com.box.l10n.mojito.service.pollableTask.PollableFuture;
import com.box.l10n.mojito.service.pollableTask.PollableTaskService;
import com.box.l10n.mojito.service.repository.RepositoryService;
import com.box.l10n.mojito.service.tm.search.TextUnitSearcherParameters;
import com.box.l10n.mojito.test.TestIdWatcher;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * End-to-end behavior of the branch Git commit: saved by a push, returned by the Git blame API, and
 * deleted when other branches take over all of the branch's text units or when the branch is
 * deleted.
 */
public class BranchGitInfoIntegrationTest extends ServiceTestBase {

  static final String PR_BRANCH = "owner/repository/pull/1";

  static final String SHA_1 = "3f9c2e1a7b4d5c6e8f9a0b1c2d3e4f5a6b7c8d9e";

  static final String SHA_2 = "aaaabbbbccccddddeeeeffff0000111122223333";

  static final String ASSET_1 = "path/to/asset1/messages.pot";

  static final String ASSET_2 = "path/to/asset2/messages.pot";

  @Rule public TestIdWatcher testIdWatcher = new TestIdWatcher();

  @Autowired RepositoryService repositoryService;

  @Autowired AssetService assetService;

  @Autowired BranchService branchService;

  @Autowired BranchRepository branchRepository;

  @Autowired BranchGitInfoRepository branchGitInfoRepository;

  @Autowired BranchGitInfoService branchGitInfoService;

  @Autowired DeleteBranchService deleteBranchService;

  @Autowired GitBlameService gitBlameService;

  @Autowired PollableTaskService pollableTaskService;

  Repository repository;

  @Before
  public void before() throws Exception {
    repository = repositoryService.createRepository(testIdWatcher.getEntityName("repository"));
  }

  /**
   * @param entries text unit name followed by its usage, for example {@code "a", "pr.js:1"}
   */
  static String pot(String... entries) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < entries.length; i += 2) {
      sb.append("#: ").append(entries[i + 1]).append("\n");
      sb.append("msgid \"").append(entries[i]).append("\"\n");
      sb.append("msgstr \"\"\n\n");
    }
    return sb.toString();
  }

  Asset push(String assetPath, String content, String branchName, String gitCommit)
      throws Exception {
    PollableFuture<Asset> assetFuture =
        assetService.addOrUpdateAssetAndProcessIfNeeded(
            repository.getId(),
            assetPath,
            content,
            false,
            branchName,
            null,
            null,
            null,
            null,
            null,
            null,
            gitCommit);
    pollableTaskService.waitForPollableTask(assetFuture.getPollableTask().getId());
    return assetFuture.get();
  }

  Branch branch(String name) {
    return branchRepository.findByNameAndRepository(name, repository);
  }

  Optional<String> storedGitCommit(String branchName) {
    return branchGitInfoRepository
        .findByBranch(branch(branchName))
        .map(BranchGitInfo::getGitCommit);
  }

  Map<String, GitBlameWithUsage> gitBlameByTextUnitName() {
    TextUnitSearcherParameters parameters = new TextUnitSearcherParameters();
    parameters.setRepositoryIds(repository.getId());
    parameters.setForRootLocale(true);
    parameters.setPluralFormsFiltered(false);
    return gitBlameService.getGitBlameWithUsages(parameters).stream()
        .collect(Collectors.toMap(GitBlameWithUsage::getTextUnitName, g -> g));
  }

  @Test
  public void pushWithCommitCreatesRowThenUpdatesIt() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);

    BranchGitInfo created = branchGitInfoRepository.findByBranch(branch(PR_BRANCH)).get();
    assertEquals(SHA_1, created.getGitCommit());

    push(ASSET_1, pot("a", "pr.js:2"), PR_BRANCH, SHA_2.toUpperCase());

    BranchGitInfo updated = branchGitInfoRepository.findByBranch(branch(PR_BRANCH)).get();
    assertEquals(created.getId(), updated.getId());
    assertEquals(SHA_2, updated.getGitCommit());
  }

  @Test
  public void resolvingBranchWithCommitStoresAndUpdatesRow() throws Exception {
    Branch branch =
        branchService.getUndeletedOrCreateBranch(repository, PR_BRANCH, null, null, null, SHA_1);
    BranchGitInfo created = branchGitInfoRepository.findByBranch(branch).get();
    assertEquals(SHA_1, created.getGitCommit());

    branchService.getUndeletedOrCreateBranch(repository, PR_BRANCH, null, null, null, SHA_2);
    BranchGitInfo updated = branchGitInfoRepository.findByBranch(branch).get();
    assertEquals(created.getId(), updated.getId());
    assertEquals(SHA_2, updated.getGitCommit());
  }

  @Test
  public void pushWithoutCommitKeepsStoredCommit() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);
    push(ASSET_1, pot("a", "pr.js:2"), PR_BRANCH, null);

    assertEquals(Optional.of(SHA_1), storedGitCommit(PR_BRANCH));
  }

  @Test
  public void pushWithInvalidCommitStoresNothing() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, "main");

    assertEquals(Optional.empty(), storedGitCommit(PR_BRANCH));
  }

  @Test
  public void pushToBranchWithoutNameStoresNothing() throws Exception {
    push(ASSET_1, pot("a", "main.js:1"), null, SHA_1);

    assertEquals(Optional.empty(), storedGitCommit(null));
  }

  @Test
  public void gitBlameReturnsCommitOfTheBranchTheUsagesComeFrom() throws Exception {
    push(ASSET_1, pot("a", "master.js:1"), "master", null);
    push(ASSET_1, pot("a", "master.js:1", "b", "pr.js:5"), PR_BRANCH, SHA_1);

    Map<String, GitBlameWithUsage> gitBlames = gitBlameByTextUnitName();

    GitBlameWithUsage fromMaster = gitBlames.get("a");
    assertEquals(branch("master").getId(), fromMaster.getBranch().getId());
    assertNull(fromMaster.getBranchGitCommit());

    GitBlameWithUsage fromPr = gitBlames.get("b");
    assertEquals(branch(PR_BRANCH).getId(), fromPr.getBranch().getId());
    assertEquals(Set.of("pr.js:5"), fromPr.getUsages());
    assertEquals(SHA_1, fromPr.getBranchGitCommit());
  }

  @Test
  public void concurrentCleanupsOfTheSameRowBothSucceed() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);
    Branch prBranch = branch(PR_BRANCH);

    // Simulates two parallel asset jobs of one mainline push deciding to delete the same row
    branchGitInfoService.deleteGitCommit(prBranch);
    branchGitInfoService.deleteGitCommit(prBranch);
    branchGitInfoService.deleteGitCommitsOfBranchesWithoutTextUnits(
        repository.getId(), List.of(PR_BRANCH));

    assertEquals(Optional.empty(), storedGitCommit(PR_BRANCH));
  }

  @Test
  public void deletingBranchDeletesRow() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);
    Branch prBranch = branch(PR_BRANCH);

    deleteBranchService.deleteBranch(repository.getId(), prBranch.getId());

    assertTrue(branch(PR_BRANCH).getDeleted());
    assertFalse(branchGitInfoRepository.findByBranch(prBranch).isPresent());
  }

  @Test
  public void deletingBranchWithoutRowSucceeds() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, null);
    Branch prBranch = branch(PR_BRANCH);

    deleteBranchService.deleteBranch(repository.getId(), prBranch.getId());

    assertTrue(branch(PR_BRANCH).getDeleted());
  }

  @Test
  public void pushWithoutCommitThatUndeletesBranchLeavesNoRow() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);
    deleteBranchService.deleteBranch(repository.getId(), branch(PR_BRANCH).getId());

    push(ASSET_1, pot("a", "pr.js:7"), PR_BRANCH, null);

    assertFalse(branch(PR_BRANCH).getDeleted());
    assertEquals(Optional.empty(), storedGitCommit(PR_BRANCH));
    GitBlameWithUsage gitBlame = gitBlameByTextUnitName().get("a");
    assertEquals(branch(PR_BRANCH).getId(), gitBlame.getBranch().getId());
    assertNull(gitBlame.getBranchGitCommit());
  }

  @Test
  public void pushWithCommitThatUndeletesBranchCreatesNewRow() throws Exception {
    push(ASSET_1, pot("a", "pr.js:1"), PR_BRANCH, SHA_1);
    deleteBranchService.deleteBranch(repository.getId(), branch(PR_BRANCH).getId());

    push(ASSET_1, pot("a", "pr.js:7"), PR_BRANCH, SHA_2);

    assertFalse(branch(PR_BRANCH).getDeleted());
    assertEquals(Optional.of(SHA_2), storedGitCommit(PR_BRANCH));
    assertEquals(SHA_2, gitBlameByTextUnitName().get("a").getBranchGitCommit());
  }
}
