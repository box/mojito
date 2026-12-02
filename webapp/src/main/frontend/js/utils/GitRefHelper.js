/**
 * Git branch used by location links when no commit is stored for the text unit's branch and the
 * repository does not configure gitDefaultBranchName.
 */
export const DEFAULT_GIT_BRANCH_NAME = "master";

class GitRefHelper {

    /**
     * Resolves the value of ${gitRef} in link templates.
     *
     * Always returns a non-empty value: lodash templates render a missing value as an empty string,
     * which would produce "blob//..." links.
     *
     * @param branchGitCommit      commit stored for the text unit's branch, null/undefined if none
     * @param gitDefaultBranchName repository's default Git branch from the link configuration
     * @returns {string} the commit if there is one, otherwise the default Git branch, otherwise master
     */
    resolveGitRef(branchGitCommit, gitDefaultBranchName) {
        if (branchGitCommit) {
            return branchGitCommit;
        }

        if (gitDefaultBranchName && gitDefaultBranchName.trim() !== "") {
            return gitDefaultBranchName.trim();
        }

        return DEFAULT_GIT_BRANCH_NAME;
    }
}

export default new GitRefHelper();
