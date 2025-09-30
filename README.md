# Git-lite (Java)

A small, educational Java implementation of core Git object operations.

## Supported commands

* `init` — Initialize a `.git` directory (creates `objects/`, `refs/`, and `HEAD`)
* `hash-object [-w] <file>` — Compute a blob SHA-1 and optionally write the blob object into `.git/objects`
* `cat-file -p <blob_sha>` — Read and print the contents of a blob object
* `write-tree` — Write tree objects for the current directory and print the resulting tree SHA
* `ls-tree --name-only <tree_sha>` — List file and directory names in a tree object
* `commit-tree <tree_sha> [-p <parent_sha>] -m <message>` — Create a commit object and print its SHA

---

## Quick start

### Project layout


### Build

From the project root:

```bash
javac -d out main/java/Main.java
```

### Run

General form:

```bash
java -cp out main.java.Main <command> [args...]
```

---

## Example workflow (matching your `git` commands)

Below are the `git` commands you provided and the equivalent commands using this Java implementation. The example SHAs are the same values you gave so you can follow the exact sequence.

### Using real `git` (for reference)

```bash
# Create a new directory and cd into it
$ mkdir test_dir && cd test_dir

# Initialize a new git repository
$ git init
Initialized empty Git repository in /path/to/test_dir/.git/

# Create a tree, get its SHA
$ echo "hello world" > test.txt
$ git add test.txt
$ git write-tree
4b825dc642cb6eb9a06

# Create the initial commit
$ git commit-tree 4b825dc642cb6eb9a06 -m "Initial commit"
3b18e512dba79e4c830

# Write some changes, get another tree SHA
$ echo "hello world 2" > test.txt
$ git add test.txt
$ git write-tree
5b825dc642cb6eb9a060

# Create a new commit with the new tree SHA
$ git commit-tree 5b825dc642cb6eb9a060 -p 3b18e512dba79e4c830 -m "Second commit"
```

### Using this Java program (equivalent steps)

```bash
# Build if not already built
javac -d out main/java/Main.java

# Initialize repository (creates .git/)
java -cp out main.java.Main init
# Output:
# Initialized git directory

# Create a file
echo "hello world" > test.txt

# Create and write a blob object for the file
# (You can compute the SHA without writing by omitting -w)
java -cp out main.java.Main hash-object -w test.txt
# prints a blob SHA (e.g., the blob SHA for "hello world")

# Write a tree for the current directory (skips .git)
java -cp out main.java.Main write-tree
# prints the tree SHA, e.g.:
# 4b825dc642cb6eb9a06

# Create the initial commit for the tree
java -cp out main.java.Main commit-tree 4b825dc642cb6eb9a06 -m "Initial commit"
# prints commit SHA, e.g.:
# 3b18e512dba79e4c830

# Edit file and write new blob/tree
echo "hello world 2" > test.txt
java -cp out main.java.Main hash-object -w test.txt
java -cp out main.java.Main write-tree
# prints new tree SHA, e.g.:
# 5b825dc642cb6eb9a060

# Create a new commit with a parent commit
java -cp out main.java.Main commit-tree 5b825dc642cb6eb9a060 -p 3b18e512dba79e4c830 -m "Second commit"
# prints new commit SHA
```

> Note: the Java program prints SHAs for objects it writes, but it does not automatically update branch refs (for example `.git/refs/heads/main`). To attach a commit to the `main` branch manually:

```bash
echo <commit-sha> > .git/refs/heads/main
```

or

```bash
printf "%s\n" <commit-sha> > .git/refs/heads/main
```

---

## Command details and behavior

### `init`

* Creates `.git/objects` and `.git/refs`, and writes `HEAD` with `ref: refs/heads/main`.
* Example output: `Initialized git directory`

### `hash-object [-w] <file>`

* Computes `SHA-1` of `blob` formatted as: `blob <size>\0<content>`
* If `-w` is passed, writes compressed object to `.git/objects/<first2>/<remaining38>`.
* Prints the 40-character hex SHA.

### `write-tree`

* Recursively walks the current directory (skips `.git`), sorts entries by name, writes `blob` objects for files and `tree` objects for directories.
* Uses file mode `100644` for files and `40000` for directories.
* Prints tree SHA.

### `cat-file -p <blob_sha>`

* Reads and decompresses the object file from `.git/objects/<first2>/<remaining38>`, finds the null separator after the header, and prints the content of the blob.

### `ls-tree --name-only <tree_sha>`

* Decompresses the tree object and prints each entry name on a separate line.

### `commit-tree <tree_sha> [-p <parent_sha>] -m <message>`

* Builds a commit object containing:

  ```
  tree <tree_sha>
  [parent <parent_sha>]  # optional
  author Coder <coder@example.com> <timestamp> +0000
  committer Coder <coder@example.com> <timestamp> +0000

  <message>
  ```
* Writes the commit object and prints its SHA.
* Does not update refs automatically.

---

## Implementation notes

* Language: Java
* Entry point: `main.java.Main`
* Hashing: SHA-1 over `"<type> <size>\0" + content`
* Compression: zlib (`DeflaterOutputStream` / `InflaterInputStream`)
* Object storage path: `.git/objects/<sha[0:2]>/<sha[2:]>`
* Tree entry format: `[mode] [filename]\0[20-byte raw SHA]`
