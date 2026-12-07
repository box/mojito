package com.box.l10n.mojito.service.branch;

import static com.box.l10n.mojito.service.assetExtraction.AssetExtractionService.PRIMARY_BRANCH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.box.l10n.mojito.entity.Branch;
import com.box.l10n.mojito.entity.BranchGitInfo;
import com.box.l10n.mojito.service.assetTextUnit.AssetTextUnitRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataRetrievalFailureException;

public class BranchGitInfoServiceTest {

  static final String SHA1 = "3f9c2e1a7b4d5c6e8f9a0b1c2d3e4f5a6b7c8d9e";

  static final String SHA256 = "3f9c2e1a7b4d5c6e8f9a0b1c2d3e4f5a6b7c8d9e3f9c2e1a7b4d5c6e8f9a0b1c";

  @Mock BranchGitInfoRepository branchGitInfoRepository;

  @Mock AssetTextUnitRepository assetTextUnitRepository;

  BranchGitInfoService branchGitInfoService;

  AutoCloseable mocks;

  Branch branch;

  @BeforeEach
  public void setUp() {
    mocks = MockitoAnnotations.openMocks(this);
    branchGitInfoService =
        new BranchGitInfoService(
            branchGitInfoRepository,
            new BranchGitInfoWriter(branchGitInfoRepository, assetTextUnitRepository));

    branch = new Branch();
    branch.setId(1L);
    branch.setName("owner/repository/pull/1");
  }

  @AfterEach
  public void tearDown() throws Exception {
    mocks.close();
  }

  BranchGitInfo saveAndCapture() {
    ArgumentCaptor<BranchGitInfo> captor = ArgumentCaptor.forClass(BranchGitInfo.class);
    verify(branchGitInfoRepository).saveAndFlush(captor.capture());
    return captor.getValue();
  }

  @Test
  public void saveGitCommitCreatesRowTheFirstTime() {
    when(branchGitInfoRepository.findByBranch(branch)).thenReturn(Optional.empty());

    branchGitInfoService.saveGitCommit(branch, SHA1);

    BranchGitInfo saved = saveAndCapture();
    assertSame(branch, saved.getBranch());
    assertEquals(SHA1, saved.getGitCommit());
  }

  @Test
  public void saveGitCommitUpdatesExistingRow() {
    BranchGitInfo existing = new BranchGitInfo();
    existing.setBranch(branch);
    existing.setGitCommit(SHA1);
    when(branchGitInfoRepository.findByBranch(branch)).thenReturn(Optional.of(existing));

    branchGitInfoService.saveGitCommit(branch, SHA256);

    assertSame(existing, saveAndCapture());
    assertEquals(SHA256, existing.getGitCommit());
  }

  @Test
  public void saveGitCommitSkipsWriteWhenUnchanged() {
    BranchGitInfo existing = new BranchGitInfo();
    existing.setBranch(branch);
    existing.setGitCommit(SHA1);
    when(branchGitInfoRepository.findByBranch(branch)).thenReturn(Optional.of(existing));

    branchGitInfoService.saveGitCommit(branch, SHA1);

    verify(branchGitInfoRepository, never()).saveAndFlush(any());
  }

  @Test
  public void saveGitCommitStoresLowercase() {
    when(branchGitInfoRepository.findByBranch(branch)).thenReturn(Optional.empty());

    branchGitInfoService.saveGitCommit(branch, SHA1.toUpperCase());

    assertEquals(SHA1, saveAndCapture().getGitCommit());
  }

  @Test
  public void saveGitCommitIgnoresValuesThatAreNotFullShas() {
    for (String invalid :
        Arrays.asList(
            "main",
            "release/1.0",
            "3f9c2e1",
            SHA1.substring(1),
            SHA1 + "0",
            SHA1.replace('3', 'g'),
            "",
            " " + SHA1)) {
      branchGitInfoService.saveGitCommit(branch, invalid);
    }

    verifyNoInteractions(branchGitInfoRepository);
  }

  @Test
  public void saveGitCommitDoesNothingWithoutValue() {
    branchGitInfoService.saveGitCommit(branch, null);

    verifyNoInteractions(branchGitInfoRepository);
  }

  @Test
  public void saveGitCommitIgnoresBranchWithoutNameAndPrimaryBranch() {
    Branch nullBranch = new Branch();
    nullBranch.setId(2L);
    branchGitInfoService.saveGitCommit(nullBranch, SHA1);

    Branch primaryBranch = new Branch();
    primaryBranch.setId(3L);
    primaryBranch.setName(PRIMARY_BRANCH);
    branchGitInfoService.saveGitCommit(primaryBranch, SHA1);

    verifyNoInteractions(branchGitInfoRepository);
  }

  @Test
  public void saveGitCommitRetriesAsUpdateWhenInsertIsRejected() {
    BranchGitInfo createdConcurrently = new BranchGitInfo();
    createdConcurrently.setBranch(branch);
    createdConcurrently.setGitCommit(SHA256);

    when(branchGitInfoRepository.findByBranch(branch))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(createdConcurrently));
    when(branchGitInfoRepository.saveAndFlush(any()))
        .thenThrow(new DataIntegrityViolationException("UK__BRANCH_GIT_INFO__BRANCH_ID"))
        .thenAnswer(invocation -> invocation.getArgument(0));

    branchGitInfoService.saveGitCommit(branch, SHA1);

    ArgumentCaptor<BranchGitInfo> captor = ArgumentCaptor.forClass(BranchGitInfo.class);
    verify(branchGitInfoRepository, times(2)).saveAndFlush(captor.capture());
    assertSame(createdConcurrently, captor.getAllValues().get(1));
    assertEquals(SHA1, createdConcurrently.getGitCommit());
  }

  @Test
  public void saveGitCommitDoesNotThrowWhenRetryFails() {
    when(branchGitInfoRepository.findByBranch(branch)).thenReturn(Optional.empty());
    when(branchGitInfoRepository.saveAndFlush(any()))
        .thenThrow(new DataIntegrityViolationException("first"))
        .thenThrow(new DataIntegrityViolationException("second"));

    branchGitInfoService.saveGitCommit(branch, SHA1);

    verify(branchGitInfoRepository, times(2)).saveAndFlush(any());
  }

  @Test
  public void saveGitCommitDoesNotThrowOnStorageFailure() {
    when(branchGitInfoRepository.findByBranch(branch))
        .thenThrow(new DataRetrievalFailureException("database down"));

    branchGitInfoService.saveGitCommit(branch, SHA1);

    verify(branchGitInfoRepository, never()).saveAndFlush(any());
  }

  @Test
  public void getGitCommitsByBranchIdsDoesNotQueryForNoBranch() {
    assertTrue(branchGitInfoService.getGitCommitsByBranchIds(Set.of()).isEmpty());

    verifyNoInteractions(branchGitInfoRepository);
  }

  @Test
  public void getGitCommitsByBranchIdsUsesOneQuery() {
    when(branchGitInfoRepository.findGitCommitsByBranchIdIn(Set.of(1L, 2L, 3L)))
        .thenReturn(
            List.of(new BranchIdToGitCommit(1L, SHA1), new BranchIdToGitCommit(3L, SHA256)));

    Map<Long, String> gitCommits =
        branchGitInfoService.getGitCommitsByBranchIds(Set.of(1L, 2L, 3L));

    assertEquals(Map.of(1L, SHA1, 3L, SHA256), gitCommits);
    verify(branchGitInfoRepository, times(1)).findGitCommitsByBranchIdIn(anyCollection());
  }

  @Test
  public void deleteGitCommitDeletesRow() {
    branchGitInfoService.deleteGitCommit(branch);

    verify(branchGitInfoRepository).deleteByBranchId(1L);
  }

  @Test
  public void deleteGitCommitDoesNotThrowOnFailure() {
    when(branchGitInfoRepository.deleteByBranchId(1L))
        .thenThrow(new DataRetrievalFailureException("database down"));

    branchGitInfoService.deleteGitCommit(branch);

    verify(branchGitInfoRepository).deleteByBranchId(1L);
  }
}
