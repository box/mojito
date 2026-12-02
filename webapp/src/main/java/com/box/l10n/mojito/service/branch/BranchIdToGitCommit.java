package com.box.l10n.mojito.service.branch;

/** Projection of {@link com.box.l10n.mojito.entity.BranchGitInfo} used for batch lookups. */
public record BranchIdToGitCommit(Long branchId, String gitCommit) {}
