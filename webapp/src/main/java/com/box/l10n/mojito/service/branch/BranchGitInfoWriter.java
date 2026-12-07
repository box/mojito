package com.box.l10n.mojito.service.branch;

import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.entity.BranchGitInfo;
import com.box.l10n.mojito.service.assetTextUnit.AssetTextUnitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes {@link BranchGitInfo} rows, each call in its own transaction.
 *
 * <p>This is a separate bean from {@link BranchGitInfoService} so that its calls go through the
 * Spring transaction proxy: {@code REQUIRES_NEW} suspends the caller's transaction, so a failure
 * here rolls back only this write and leaves the caller's transaction usable.
 *
 * <p>Methods throw on failure. {@link BranchGitInfoService} catches and logs the errors.
 */
@Component
public class BranchGitInfoWriter {

  static Logger logger = LoggerFactory.getLogger(BranchGitInfoWriter.class);

  private final BranchGitInfoRepository branchGitInfoRepository;

  private final AssetTextUnitRepository assetTextUnitRepository;

  public BranchGitInfoWriter(
      BranchGitInfoRepository branchGitInfoRepository,
      AssetTextUnitRepository assetTextUnitRepository) {
    this.branchGitInfoRepository = branchGitInfoRepository;
    this.assetTextUnitRepository = assetTextUnitRepository;
  }

  /**
   * Creates or updates the row of the branch with the given commit, skipping the write if the
   * stored commit is the same.
   *
   * @param gitCommit a normalized full SHA
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void saveGitCommit(Branch branch, String gitCommit) {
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

  /** Deletes the row of the branch, if any. */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void deleteGitCommit(Long branchId) {
    int deleted = branchGitInfoRepository.deleteByBranchId(branchId);
    logger.debug("Deleted {} git commit row(s) for branch id: {}", deleted, branchId);
  }
}
