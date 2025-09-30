# Git-lite (Java)

A small, educational Java implementation of core Git object operations.
This program implements a subset of Git plumbing commands so you can see how Git stores objects and builds trees and commits.

Features

* Initialize a `.git` directory (`init`)
* Compute blob SHA-1 and optionally write the blob object (`hash-object [-w] <file>`)
* Read and print a blob object (`cat-file -p <blob_sha>`)
* List names in a tree object (`ls-tree --name-only <tree_sha>`)
* Write a tree object for the current directory (`write-tree`)
* Create a commit object from a tree (`commit-tree <tree_sha> [-p <parent_sha>] -m <message>`)

This project is intentionally small and focused on learning Git internals.

---

# Quick start

## Files layout

Place the provided `Main.java` in a folder structure matching its package:

```
main/java/Main.java
```

The program's package is `main.java` so the path must match.

## Build

From the project root:

```bash
javac -d out main/java/Main.java
```

## Run

General form:

```bash
java -cp out main.java.Main <command> [args...]
```

Example: initialize a new repository

```bash
java -cp out main.java.Main init
# Output:
# Initialized git directory
```

---

# Commands and examples

All examples assume you run the Java command with `-cp out main.java.Main`.

## `init`

Create a `.git` folder with `objects`, `refs`, and a `HEAD` file pointing to `refs/heads/main`.

```bash
java -cp out main.java.Main init
# Initialized git directory
```

After `init` you will have:

```
.git/
  HEAD                # contains "ref: refs/heads/main"
  objects/            # objects will be stored as .git/objects/aa/<38-hex>
  refs/
```

## `hash-object [-w] <file>`

Compute the SHA-1 for a file as Git does and print it. If `-w` is provided, write the compressed object under `.git/objects`.

```bash
echo "hello" > hello.txt
java -cp out main.java.Main hash-object hello.txt
# prints: e.g. 3b18e8a0f... (40 hex chars)

# Write object to .git
java -cp out main.java.Main hash-object -w hello.txt
# prints the sha and saves the object under .git/objects/<first2>/<remaining38>
```

Implementation notes

* Header used: `blob <size>\0` + content
* SHA-1 calculated over the header + content
* Object stored compressed using zlib in `.git/objects/<xx>/<yyyy...>`

## `cat-file -p <blob_sha>`

Print the content of a blob object.

```bash
java -cp out main.java.Main cat-file -p <blob_sha>
# prints the original file content (no trailing newline added by program)
```

Notes

* The program locates `.git/objects/<sha[0:2]>/<sha[2:]>`, decompresses and extracts content after the first null byte.

## `write-tree`

Recursively generate tree objects from the current directory and write the resulting tree object. Prints the tree SHA.

```bash
java -cp out main.java.Main write-tree
# prints a tree SHA like: 0f3c4a...
```

Behavior

* Skips the `.git` directory
* Sorts entries lexicographically by name
* For files: mode `100644`
* For directories: mode `40000`
* Creates blob objects for files and tree objects for subdirectories, writing objects under `.git/objects`
* Uses exact Git header `tree <size>\0` before hashing and storing

## `ls-tree --name-only <tree_sha>`

List file and directory names stored in a tree object.

```bash
java -cp out main.java.Main ls-tree --name-only <tree_sha>
# prints each entry name on a separate line
```

Notes

* This command only prints names, not modes or SHAs.
* It expects a valid tree object under `.git/objects`.

## `commit-tree <tree_sha> [-p <parent_sha>] -m <message>`

Create a commit object for the given tree. Prints the commit SHA.

```bash
# Create commit without parent
java -cp out main.java.Main commit-tree <tree_sha> -m "Initial commit"
# prints commit sha

# With parent commit
java -cp out main.java.Main commit-tree <tree_sha> -p <parent_sha> -m "Add README"
```

What gets written to the commit object

```
tree <tree_sha>
[parent <parent_sha>   <- optional]
author Coder <coder@example.com> <timestamp> +0000
committer Coder <coder@example.com> <timestamp> +0000

<message>
```

Important

* The `author` and `committer` are hardcoded to `Coder <coder@example.com>` and the timezone is `+0000`.
* The commit object is written and its SHA printed, but the program does not update refs or HEAD automatically. To attach the commit to a branch you must manually write the SHA into `.git/refs/heads/main` or update `HEAD`.

---

# Implementation details

* Language: Java
* Main entry: `main.java.Main`
* Object hashing: SHA-1 over `"<type> <size>\0" + contents`
* Compression: zlib via `DeflaterOutputStream` for writing and `InflaterInputStream` for reading
* Object storage: `.git/objects/<sha[0:2]>/<sha[2:]>` (raw compressed bytes)
* Tree format: `[mode] [filename]\0[20-byte raw SHA]` (concatenated entries)
* The project uses `MessageDigest.getInstance("SHA-1")` for hashing

---

# Design choices and limitations

* Limitations

  * No support for updating refs automatically after commit. `init` sets HEAD to `refs/heads/main`, but commits do not change refs.
  * Author/committer are hardcoded.
  * No support for executable bits, symbolic links, submodules, or other Git features.
  * No packing of objects, no garbage collection, no reflogs.
  * No handling for corrupted objects beyond basic exceptions.
  * Error messages are printed to stdout in a simple form.
* The code expects valid SHA-1 hex strings where required. Passing invalid or truncated SHAs will cause errors.

--