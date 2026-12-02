package com.box.l10n.mojito.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Git information of a {@link Branch}: the commit its strings were last extracted from.
 *
 * <p>There is at most one row per branch. The branch does not reference this entity.
 */
@Entity
@Table(
    name = "branch_git_info",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "UK__BRANCH_GIT_INFO__BRANCH_ID",
          columnNames = {"branch_id"})
    })
public class BranchGitInfo extends AuditableEntity {

  /** Full SHA-1 (40 characters) or SHA-256 (64 characters) commit, in lowercase. */
  public static final int GIT_COMMIT_MAX_LENGTH = 64;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(
      name = "branch_id",
      nullable = false,
      foreignKey = @ForeignKey(name = "FK__BRANCH_GIT_INFO__BRANCH_ID"))
  private Branch branch;

  @Column(name = "git_commit", length = GIT_COMMIT_MAX_LENGTH, nullable = false)
  private String gitCommit;

  public Branch getBranch() {
    return branch;
  }

  public void setBranch(Branch branch) {
    this.branch = branch;
  }

  public String getGitCommit() {
    return gitCommit;
  }

  public void setGitCommit(String gitCommit) {
    this.gitCommit = gitCommit;
  }
}
