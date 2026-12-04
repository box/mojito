package com.box.l10n.mojito.service.branch;

import static com.box.l10n.mojito.service.assetExtraction.AssetExtractionService.PRIMARY_BRANCH;

import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.entity.BranchGitInfo;
import com.box.l10n.mojito.service.assetTextUnit.AssetTextUnitRepository;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores the Git commit a {@link Branch}'s strings were extracted from, so that location links can
 * point at the code the usages come from.
 *
 * <p>The commit only improves links: no method of this service throws on a storage failure. Errors
 * are logged and the caller (an asset import, an asset extraction or a branch deletion) continues.
 * Each write runs in its own transaction so that a failure cannot roll back the caller's work.
 */
@Service
public class BranchGitInfoService {

  static Logger logger = LoggerFactory.getLogger(BranchGitInfoService.class);

  /** Full SHA-1 (40) or SHA-256 (64) hexadecimal commit. Safe in a URL path without encoding. */
  static final Pattern FULL_GIT_COMMIT_PATTERN =
      Pattern.compile("^(?:[0-9a-fA-F]{40}|[0-9a-fA-F]{64})$");

  private final BranchGitInfoRepository branchGitInfoRepository;

  private final AssetTextUnitRepository assetTextUnitRepository;

  public BranchGitInfoService(
      BranchGitInfoRepository branchGitInfoRepository,
      AssetTextUnitRepository assetTextUnitRepository) {
    this.branchGitInfoRepository = branchGitInfoRepository;
    this.assetTextUnitRepository = assetTextUnitRepository;
  }

  /**
   * @return the commit in lowercase if it is a full SHA, {@code null} otherwise
   */
  static String normalizeGitCommit(String gitCommit) {
    if (gitCommit == null || !FULL_GIT_COMMIT_PATTERN.matcher(gitCommit).matches()) {
      return null;
    }
    return gitCommit.toLowerCase(Locale.ROOT);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  void saveGitCommitInNewTransaction(Branch branch, String gitCommit) {
    BranchGitInfo branchGitInfo =
        branchGitInfoRepository
            .findByBranch(branch)
            .orElseGet(
                () -> {
                  BranchGitInfo newBranchGitInfo = new BranchGitInfo();
                  newBranchGitInfo.setBranch(branch);
                  return newBranchGitInfo;
                });

    if (gitCommit.equals(branchGitInfo.getGitCommit())) {
      logger.debug("Git commit of branch '{}' is unchanged", branch.getName());
      return;
    }

    logger.debug("Save git commit '{}' for branch '{}'", gitCommit, branch.getName());
    branchGitInfo.setGitCommit(gitCommit);
    branchGitInfoRepository.saveAndFlush(branchGitInfo);
  }

  /**
   * Saves the commit of a branch, creating its row the first time and updating it afterwards.
   *
   * <p>A {@code null} commit leaves the stored value unchanged. Commits that are not full SHAs, and
   * commits for the branch without a name or for the primary branch, are ignored.
   *
   * <p>Two pushes for the same branch can race to create the first row. The unique constraint on
   * the branch rejects one of them, which is then retried once as an update of the other's row.
   */
  public void saveGitCommit(Branch branch, String gitCommit) {
    if (gitCommit == null) {
      return;
    }

    if (branch.getName() == null) {
      logger.debug("Branch without a name, ignore git commit: {}", gitCommit);
      return;
    }

    if (PRIMARY_BRANCH.equals(branch.getName())) {
      logger.debug("Primary branch, ignore git commit: {}", gitCommit);
      return;
    }

    String normalizedGitCommit = normalizeGitCommit(gitCommit);
    if (normalizedGitCommit == null) {
      logger.warn(
          "Ignore git commit '{}' for branch '{}', it must be a full SHA (40 or 64 hexadecimal characters)",
          gitCommit,
          branch.getName());
      return;
    }

    try {
      try {
        saveGitCommitInNewTransaction(branch, normalizedGitCommit);
      } catch (DataIntegrityViolationException e) {
        logger.info(
            "Git commit of branch '{}' was saved concurrently, retry as an update",
            branch.getName());
        saveGitCommitInNewTransaction(branch, normalizedGitCommit);
      }
    } catch (Exception e) {
      logger.error(
          "Failed to save git commit '{}' for branch '{}'",
          normalizedGitCommit,
          branch.getName(),
          e);
    }
  }

  /**
   * Looks up the commits of several branches in one query.
   *
   * @return branch id to commit, only for branches that have a stored commit
   */
  public Map<Long, String> getGitCommitsByBranchIds(Collection<Long> branchIds) {
    if (branchIds.isEmpty()) {
      return Map.of();
    }
    return branchGitInfoRepository.findGitCommitsByBranchIdIn(branchIds).stream()
        .collect(Collectors.toMap(BranchIdToGitCommit::branchId, BranchIdToGitCommit::gitCommit));
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  void deleteGitCommitInNewTransaction(Long branchId) {
    int deleted = branchGitInfoRepository.deleteByBranchId(branchId);
    logger.debug("Deleted {} git commit row(s) for branch id: {}", deleted, branchId);
  }

  /**
   * Deletes the commit of a branch, if any. Used when the branch is deleted: a later push that
   * undeletes the branch must not pair its new usages with the old commit.
   */
  public void deleteGitCommit(Branch branch) {
    try {
      deleteGitCommitInNewTransaction(branch.getId());
    } catch (Exception e) {
      logger.error("Failed to delete git commit of branch id: {}", branch.getId(), e);
    }
  }
}
