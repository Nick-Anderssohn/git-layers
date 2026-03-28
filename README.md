# git-layers

A CLI tool for grouping gitignored files into **layers** — separately version-controlled sets of files that live alongside your main repository.

## The Problem

AI-powered dev tools like [GSD](https://github.com/gsd-build/get-shit-done), Claude Code, Cursor, and others write files to hidden directories (`.planning/`, `.claude/`, etc.) in your repo. These files are gitignored, which means:

- They have **no version control** of their own
- They can't be **shared across machines**
- If two tools write to the same directory, files get **overwritten or lost**
- There's no way to **back up or restore** tool-specific state

git-layers solves this by letting you manage groups of gitignored files as separate git repositories, all sharing the same working directory as your main repo.

## How It Works

```
your-project/
├── .git/                    ← main repo
├── .git-layers.json         ← layer configuration
├── .gitignore               ← includes .planning, .claude, etc.
├── .planning/               ← layer: "planning" → backed by its own git repo
├── .claude/                 ← layer: "claude" → backed by its own git repo
├── src/
│   └── ...
└── ...
```

Each layer's files are mirrored to a backing repository stored at `~/.git-layers/repositories/<project>/<layer>/repository`. You can save, reset, and run git commands against each layer independently.

## Installation

### Build from Source

Requires Kotlin/Native (Kotlin 2.3.20+).

```bash
git clone https://github.com/your-user/git-layers.git
cd git-layers
./gradlew nativeBinaries
```

The binary is output to `build/bin/native/releaseExecutable/git-layers.kexe`. Copy it to your PATH:

```bash
cp build/bin/native/releaseExecutable/git-layers.kexe /usr/local/bin/git-layers
```

## Configuration

Create a `.git-layers.json` in the root of your repository:

```json
{
    "layers": [
        {
            "name": "planning",
            "backingRepository": "git@github.com:you/my-project-planning.git",
            "files": [
                ".planning"
            ]
        },
        {
            "name": "claude",
            "backingRepository": "git@github.com:you/my-project-claude.git",
            "files": [
                ".claude"
            ]
        }
    ]
}
```

### Layer Properties

| Property | Description |
|----------|-------------|
| `name` | Unique name for the layer |
| `backingRepository` | Git remote URL where layer files are stored |
| `files` | List of gitignore-style patterns defining which files belong to this layer |

**Rules:**
- All patterns in `files` must also appear in your `.gitignore`
- File patterns cannot overlap between layers
- Patterns follow gitignore syntax (`*`, `**`, `?`, directory names)

## Usage

### Save layer files

Copy layer files to the backing repo and commit:

```bash
git-layers planning save
```

This snapshots the current state of all files matching the layer's patterns into the backing repository with an auto-generated commit message.

### Reset layer files

Restore layer files from the backing repo:

```bash
git-layers planning reset
```

This overwrites local files with the version from the backing repo. You'll be prompted for confirmation unless you pass `--force`:

```bash
git-layers planning reset --force
```

### Run git commands against a layer

Proxy any git command to the layer's backing repository:

```bash
git-layers planning git status
git-layers planning git log --oneline
git-layers planning git push origin main
git-layers planning git diff
```

Files are synced to the backing repo before the command runs, and synced back for commands that modify the working tree (checkout, pull, merge, etc.).

### Validate configuration

Check your `.git-layers.json` for errors:

```bash
git-layers config validate
```

This validates:
- JSON syntax and schema
- Required fields on each layer
- No duplicate layer names
- All file patterns are in `.gitignore`
- No overlapping patterns between layers

## Example Workflow

```bash
# Set up a layer for your AI planning files
echo '.planning' >> .gitignore
cat > .git-layers.json << 'EOF'
{
    "layers": [
        {
            "name": "planning",
            "backingRepository": "git@github.com:you/my-project-planning.git",
            "files": [".planning"]
        }
    ]
}
EOF

# Validate the config
git-layers config validate

# After working with your AI tools, save the planning files
git-layers planning save

# Push to remote
git-layers planning git push origin main

# On another machine, pull and restore
git-layers planning git pull origin main
git-layers planning reset --force
```

## Storage Layout

Layer backing repositories are stored locally at:

```
~/.git-layers/
  repositories/
    <project-name>/
      <layer-name>/
        repository/    # git clone of the backing repo
```

The project name is derived from your main repo's `origin` remote URL, or the directory name if no remote is configured.

## Tech Stack

- **Kotlin/Native** — compiles to a standalone native binary, no JVM required
- **kotlinx.serialization** — JSON parsing
- **Clikt** — CLI argument parsing

## License

MIT
