package com.box.l10n.mojito.service.branch;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.service.asset.AssetService;
import com.box.l10n.mojito.service.assetTextUnit.AssetTextUnitRepository;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataRetrievalFailureException;

public class DeleteBranchServiceGitInfoTest {

  @Mock BranchRepository branchRepository;

  @Mock AssetService assetService;

  @Mock BranchGitInfoRepository branchGitInfoRepository;

  @Mock AssetTextUnitRepository assetTextUnitRepository;

  DeleteBranchService deleteBranchService;

  AutoCloseable mocks;

  Branch branch;

  @BeforeEach
  public void setUp() {
    mocks = MockitoAnnotations.openMocks(this);
    deleteBranchService =
        new DeleteBranchService(
            branchRepository,
            assetService,
            new BranchGitInfoService(
                branchGitInfoRepository,
                new BranchGitInfoWriter(branchGitInfoRepository, assetTextUnitRepository)));

    branch = new Branch();
    branch.setId(1L);
    branch.setName("owner/repository/pull/1");
    branch.setDeleted(false);
    when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
    when(assetService.findAllAssetIds(anyLong(), isNull(), anyBoolean(), anyBoolean(), anyLong()))
        .thenReturn(Set.of());
  }

  @AfterEach
  public void tearDown() throws Exception {
    mocks.close();
  }

  @Test
  public void deletesRowAfterMarkingBranchDeleted() {
    deleteBranchService.deleteBranch(10L, 1L);

    assertTrue(branch.getDeleted());
    InOrder inOrder = inOrder(branchRepository, branchGitInfoRepository);
    inOrder.verify(branchRepository).save(branch);
    inOrder.verify(branchGitInfoRepository).deleteByBranchId(1L);
  }

  @Test
  public void branchIsStillDeletedWhenDeletingRowFails() {
    when(branchGitInfoRepository.deleteByBranchId(any()))
        .thenThrow(new DataRetrievalFailureException("database down"));

    deleteBranchService.deleteBranch(10L, 1L);

    assertTrue(branch.getDeleted());
    inOrder(branchRepository).verify(branchRepository).save(branch);
  }
}
