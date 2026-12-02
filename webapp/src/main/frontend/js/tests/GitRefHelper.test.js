import GitRefHelper, { DEFAULT_GIT_BRANCH_NAME } from '../utils/GitRefHelper.js';
import LinkHelper from '../utils/LinkHelper.jsx';

const SHA = '3f9c2e1a7b4d5c6e8f9a0b1c2d3e4f5a6b7c8d9e';
const LOCATION_URL_TEMPLATE = 'https://github.com/pinternal/pinboard/blob/${gitRef}/${filePath}#L${lineNumber}';

function renderLocationHref(branchGitCommit, gitDefaultBranchName) {
  const params = {
    filePath: 'src/app/file.js',
    lineNumber: '42',
    textUnitName: 'name',
    assetPath: 'messages.pot',
    usage: 'src/app/file.js:42',
    gitRef: GitRefHelper.resolveGitRef(branchGitCommit, gitDefaultBranchName),
  };
  return LinkHelper.renderLinkOrLabel(LOCATION_URL_TEMPLATE, '${usage}', params).props.href;
}

describe('GitRefHelper.resolveGitRef', () => {
  it('uses the stored commit, with or without gitDefaultBranchName', () => {
    expect(GitRefHelper.resolveGitRef(SHA, undefined)).toBe(SHA);
    expect(GitRefHelper.resolveGitRef(SHA, null)).toBe(SHA);
    expect(GitRefHelper.resolveGitRef(SHA, 'main')).toBe(SHA);
  });

  it('falls back to master when gitDefaultBranchName is not configured', () => {
    expect(DEFAULT_GIT_BRANCH_NAME).toBe('master');
    expect(GitRefHelper.resolveGitRef(null, undefined)).toBe('master');
    expect(GitRefHelper.resolveGitRef(undefined, null)).toBe('master');
  });

  it('falls back to gitDefaultBranchName when configured', () => {
    expect(GitRefHelper.resolveGitRef(null, 'main')).toBe('main');
    expect(GitRefHelper.resolveGitRef(undefined, 'main')).toBe('main');
  });

  it('falls back to master when gitDefaultBranchName is blank', () => {
    expect(GitRefHelper.resolveGitRef(null, '')).toBe('master');
    expect(GitRefHelper.resolveGitRef(null, '   ')).toBe('master');
  });

  it('treats an empty commit as no commit', () => {
    expect(GitRefHelper.resolveGitRef('', 'main')).toBe('main');
  });
});

describe('location links with ${gitRef}', () => {
  it('links a pull request branch with a stored commit to the commit', () => {
    const expected = `https://github.com/pinternal/pinboard/blob/${SHA}/src/app/file.js#L42`;
    expect(renderLocationHref(SHA, undefined)).toBe(expected);
    expect(renderLocationHref(SHA, 'main')).toBe(expected);
  });

  it('links to master without a stored commit or gitDefaultBranchName', () => {
    expect(renderLocationHref(null, undefined))
      .toBe('https://github.com/pinternal/pinboard/blob/master/src/app/file.js#L42');
    expect(renderLocationHref(null, ''))
      .toBe('https://github.com/pinternal/pinboard/blob/master/src/app/file.js#L42');
  });

  it('links to gitDefaultBranchName without a stored commit', () => {
    expect(renderLocationHref(null, 'main'))
      .toBe('https://github.com/pinternal/pinboard/blob/main/src/app/file.js#L42');
  });

  it('keeps the slash of a fallback branch name unescaped', () => {
    expect(renderLocationHref(null, 'release/1.0'))
      .toBe('https://github.com/pinternal/pinboard/blob/release/1.0/src/app/file.js#L42');
  });

  it('provides an encoded variant for query strings', () => {
    const link = LinkHelper.renderLinkOrLabel(
      'https://example.com/search?ref=${encodedGitRef}',
      'label',
      { gitRef: GitRefHelper.resolveGitRef(null, 'release/1.0') });
    expect(link.props.href).toBe('https://example.com/search?ref=release%2F1.0');
  });

  it('resolves ${gitRef} in a single-link template', () => {
    const params = {
      textUnitName: 'name',
      assetPath: 'messages.pot',
      gitRef: GitRefHelper.resolveGitRef(SHA, 'main'),
    };
    const link = LinkHelper.renderLinkOrLabel(
      'https://github.com/pinternal/pinboard/blob/${gitRef}/${assetPath}',
      '${textUnitName}',
      params);
    expect(link.props.href).toBe(`https://github.com/pinternal/pinboard/blob/${SHA}/messages.pot`);
  });

  it('renders a template without ${gitRef} as before', () => {
    const params = { filePath: 'a.js', lineNumber: '1', usage: 'a.js:1' };
    const before = LinkHelper.renderLinkOrLabel(
      'https://github.com/pinternal/pinboard/blob/master/${filePath}#L${lineNumber}', '${usage}', params);
    const after = LinkHelper.renderLinkOrLabel(
      'https://github.com/pinternal/pinboard/blob/master/${filePath}#L${lineNumber}', '${usage}',
      Object.assign({}, params, { gitRef: SHA }));
    expect(after.props.href).toBe(before.props.href);
    expect(after.props.href).toBe('https://github.com/pinternal/pinboard/blob/master/a.js#L1');
  });
});
