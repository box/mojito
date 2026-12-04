---
layout: doc
title:  "Text unit information"
categories: guides
permalink: /docs/guides/git-blame-info/
---

When you use `Mojito`, you may need additional information about the text units related to who created them and what
commit introduced them. 

This information about the text unit can be extracted using the `git-blame` command from the `mojito-cli`. This command
uses the [git-blame](https://git-scm.com/docs/git-blame) command to extract the the information about the text unit.

Depending on the file type, the `blame` command can be run on the lines of the source resource files or read in the usage locations from the resource files to use to get the `blame` information from 
the code base.

### Blame source files

The simplest call is

    mojito git-blame -r MyRepo
    
This will look for all supported file types and get the `blame` information for the strings in these files.

For example, if you have a Android strings file (`res/values/strings.xml`)

    <?xml version="1.0" encoding="utf-8"?>
    <resources>
        <string name="hello" description="Greeting from Main UI">Hello!</string>
    </resources> 
    
Then run 

    mojito git-blame -r MyRepo
    
The command will run `git blame` on the file `res/values/strings.xml` and save the information with the `hello` text unit.

The command can also be run on specified file types using the `-ft` parameter

    mojito git-blame -r MyRepo -ft FileType
    
### Blame with usages
    
Certain file types that include the usage of the text unit in the codebase have a `GitBlameType` defined as 
`TEXT_UNIT_USAGES`. Such file types include PO, MacStrings, and MacStringsdict. This enables extracting the 
information from string location in the code base and not from the source file directly.

For example, if you have a PO file (`messages.pot`) with an entry

    #. Greeting from Main UI
    #: file.js:2
    msgctxt "hello"
    msgid "Hello!"
    msgstr ""
    
Then run

    mojito git-blame -r MyRepo -ft PO
    
The command will extract the location from the file and run `git blame` on the file `file.js` on line 2. 

### Location links

The text unit information modal in the workbench can show each location as a link to the code. Links are built from
templates set per repository in the server configuration:

```properties
l10n.link.MyRepo.location.useUsage=true
l10n.link.MyRepo.location.url=https://github.com/org/repo/blob/${gitRef}/${filePath}#L${lineNumber}
l10n.link.MyRepo.location.label=${filePath}:${lineNumber}
```

When `useUsage` is `true`, one link is rendered per usage. The templates can use `${filePath}`, `${lineNumber}`,
`${usage}`, `${textUnitName}`, `${assetPath}` and `${gitRef}`. `extractorPrefixRegex` can be set to strip a prefix from
the usages before they are rendered.

#### Link to the commit of a branch

A string that was only added in an unmerged pull request doesn't exist on the default branch yet. A template with a
hard-coded branch, such as `.../blob/master/${filePath}`, opens a missing file or the wrong line for that string.

Use `${gitRef}` instead of the branch name in the template. It resolves to the first of these that has a value:

1. The commit that the branch owning the string was extracted from.
2. The `gitDefaultBranchName` of the repository.
3. `master`.

Set `gitDefaultBranchName` when the default branch of the repository isn't `master`:

```properties
l10n.link.MyRepo.gitDefaultBranchName=main
```

The commit of a branch is stored when the branch is pushed with `extraction-diff`. Pass the full SHA of the commit the
extraction ran on with `--push-to-branch-git-commit` (`-pbgc`):

```bash
mojito extraction-diff -c current -b base -p MyRepo -pb branchName -pbc branchOwner -pbgc "$(git rev-parse HEAD)"
```

- Only full SHAs (40 or 64 hexadecimal characters) are stored. Short SHAs and branch names are logged and ignored, and
  `${gitRef}` falls back to the default branch.
- A push without `-pbgc` keeps the commit already stored for the branch. Pass the flag on every push so that links follow
  the latest commit of the pull request.
- No commit is stored for the primary branch (`master`). Strings owned by it link to the default branch.
- Deleting a branch removes its commit.

Templates without `${gitRef}` render as before, so existing configurations don't need to change.
