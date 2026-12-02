package com.box.l10n.mojito.service.branch;

import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.entity.BranchGitInfo;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

@RepositoryRestResource(exported = false)
public interface BranchGitInfoRepository extends JpaRepository<BranchGitInfo, Long> {

  Optional<BranchGitInfo> findByBranch(Branch branch);

  @Query(
      """
      select new com.box.l10n.mojito.service.branch.BranchIdToGitCommit(bgi.branch.id, bgi.gitCommit)
      from BranchGitInfo bgi
      where bgi.branch.id in :branchIds
      """)
  List<BranchIdToGitCommit> findGitCommitsByBranchIdIn(
      @Param("branchIds") Collection<Long> branchIds);

  @Query(
      """
      select bgi.branch.id
      from BranchGitInfo bgi
      where bgi.branch.repository.id = :repositoryId and bgi.branch.name in :branchNames
      """)
  List<Long> findBranchIdsByRepositoryIdAndBranchNameIn(
      @Param("repositoryId") Long repositoryId,
      @Param("branchNames") Collection<String> branchNames);

  /** Bulk delete, so deleting a missing row is a no-op rather than an error. */
  @Modifying
  @Query("delete from BranchGitInfo bgi where bgi.branch.id = :branchId")
  int deleteByBranchId(@Param("branchId") Long branchId);
}
