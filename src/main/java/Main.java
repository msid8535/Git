package main.java;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

public class Main {
  public static void main(String[] args) {
    System.err.println("Logs from your program will appear here!");
    final String command = args[0];
    switch (command) {
      case "init" -> {
        final File root = new File(".git");
        new File(root, "objects").mkdirs();
        new File(root, "refs").mkdirs();
        final File head = new File(root, "HEAD");
        try {
          head.createNewFile();
          Files.write(head.toPath(), "ref: refs/heads/main\n".getBytes());
          System.out.println("Initialized git directory");
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
      }

      case "hash-object" -> {
        if (args.length < 2) {
          System.out.println("Usage: hash-object [-w] <file>");
          return;
        }
        boolean write = false;
        String fileName;
        if (args[1].equals("-w")) {
          if (args.length != 3) {
            System.out.println("Usage: hash-object [-w] <file>");
            return;
          }
          write = true;
          fileName = args[2];
        } else {
          fileName = args[1];
        }

        try {
          byte[] fileBytes = Files.readAllBytes(Path.of(fileName));
          String header = "blob " + fileBytes.length + "\0";
          byte[] blob = concat(header.getBytes(), fileBytes);

          byte[] sha1Hash = sha1(blob);
          String sha1Hex = bytesToHex(sha1Hash);
          System.out.println(sha1Hex);

          if (write) {
            writeObject(sha1Hex, blob);
          }
        } catch (IOException e) {
          System.out.println("Error: " + e.getMessage());
        }
      }

      case "cat-file" -> {
        if (args.length != 3 || !args[1].equals("-p")) {
          System.out.println("Usage: cat-file -p <blob_sha>");
          return;
        }
        String blobSha = args[2];
        try {
          String dir = ".git/objects/" + blobSha.substring(0, 2);
          String file = blobSha.substring(2);
          Path objectPath = Path.of(dir, file);

          byte[] compressed = Files.readAllBytes(objectPath);
          byte[] decompressed = zlibDecompress(compressed);

          int nullByteIndex = -1;
          for (int i = 0; i < decompressed.length; i++) {
            if (decompressed[i] == 0) {
              nullByteIndex = i;
              break;
            }
          }
          if (nullByteIndex != -1) {
            String content = new String(decompressed, nullByteIndex + 1,
                                        decompressed.length - nullByteIndex - 1);
            System.out.print(content);
          } else {
            System.out.println("Invalid blob");
          }
        } catch (IOException e) {
          System.out.println("Error reading blob object:" + e.getMessage());
        }
      }

      case "ls-tree" -> {
        if (args.length != 3 || !args[1].equals("--name-only")) {
          System.out.println("Usage: ls-tree --name-only <tree_sha>");
          return;
        }
        String treeSha = args[2];
        try {
          String dir = ".git/objects/" + treeSha.substring(0, 2);
          String file = treeSha.substring(2);
          Path objectPath = Path.of(dir, file);

          byte[] compressed = Files.readAllBytes(objectPath);
          byte[] decompressed = zlibDecompress(compressed);

          int index = 0;
          while (decompressed[index] != 0) index++;
          index++;

          while (index < decompressed.length) {
            while (decompressed[index] != ' ') index++;
            index++;
            int nullIndex = index;
            while (decompressed[nullIndex] != 0) nullIndex++;
            String name = new String(decompressed, index, nullIndex - index);
            System.out.println(name);
            index = nullIndex + 1 + 20;
          }
        } catch (IOException e) {
          System.out.println("Error reading tree object:" + e.getMessage());
        }
      }

      case "write-tree" -> {
        try {
          String treeSha = writeTree(Path.of("."));
          System.out.println(treeSha);
        } catch (IOException e) {
          System.out.println("Error writing tree: " + e.getMessage());
        }
      }
      case "commit-tree" -> {
        if (args.length < 4) {
          System.out.println("Usage: commit-tree <tree_sha> [-p <parent_sha>] -m <message>");
          return;
        }

        String treeSha = args[1];
        String parentSha = null;
        String message = null;

        // Parse args
        for (int i = 2; i < args.length; i++) {
          if (args[i].equals("-p")) {
            parentSha = args[++i];
          } else if (args[i].equals("-m")) {
            message = args[++i];
          }
        }

        if (message == null) {
          System.out.println("Commit message required with -m");
          return;
        }

        try {
          long timestamp = System.currentTimeMillis() / 1000;
          String author = "Coder <coder@example.com>";
          String tz = "+0000";

          StringBuilder commitContent = new StringBuilder();
          commitContent.append("tree ").append(treeSha).append("\n");
          if (parentSha != null) {
            commitContent.append("parent ").append(parentSha).append("\n");
          }
          commitContent.append("author ").append(author).append(" ").append(timestamp).append(" ").append(tz).append("\n");
          commitContent.append("committer ").append(author).append(" ").append(timestamp).append(" ").append(tz).append("\n");
          commitContent.append("\n");
          commitContent.append(message).append("\n");

          byte[] commitBytes = commitContent.toString().getBytes();
          String header = "commit " + commitBytes.length + "\0";
          byte[] commitObject = concat(header.getBytes(), commitBytes);

          String commitSha = bytesToHex(sha1(commitObject));
          writeObject(commitSha, commitObject);
          System.out.println(commitSha);
        } catch (IOException e) {
          System.out.println("Error writing commit: " + e.getMessage());
        }
      }
      default -> System.out.println("Unknown command: " + command);
    }
  }

  private static byte[] concat(byte[] a, byte[] b) {
    byte[] result = new byte[a.length + b.length];
    System.arraycopy(a, 0, result, 0, a.length);
    System.arraycopy(b, 0, result, a.length, b.length);
    return result;
  }

  private static String bytesToHex(byte[] bytes) {
    StringBuilder sb = new StringBuilder();
    for (byte b : bytes) {
      sb.append(String.format("%02x", b));
    }
    return sb.toString();
  }

  private static byte[] sha1(byte[] data) {
    try {
      MessageDigest md = MessageDigest.getInstance("SHA-1");
      return md.digest(data);
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException(e);
    }
  }

  private static byte[] zlibCompress(byte[] data) throws IOException {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (DeflaterOutputStream deflater = new DeflaterOutputStream(baos)) {
      deflater.write(data);
    }
    return baos.toByteArray();
  }

  private static byte[] zlibDecompress(byte[] data) throws IOException {
    ByteArrayInputStream byteStream = new ByteArrayInputStream(data);
    InflaterInputStream inflater = new InflaterInputStream(byteStream);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[8192];
    int n;
    while ((n = inflater.read(buffer)) != -1) {
      out.write(buffer, 0, n);
    }
    inflater.close();
    return out.toByteArray();
  }

  private static void writeObject(String sha1Hex, byte[] data) throws IOException {
    byte[] compressed = zlibCompress(data);
    String dir = ".git/objects/" + sha1Hex.substring(0, 2);
    String file = sha1Hex.substring(2);
    File dirFile = new File(dir);
    dirFile.mkdirs();
    Path objectPath = Path.of(dir, file);
    if (!Files.exists(objectPath)) {
      Files.write(objectPath, compressed);
    }
  }

  private static String writeBlob(Path filePath) throws IOException {
    byte[] fileBytes = Files.readAllBytes(filePath);
    String header = "blob " + fileBytes.length + "\0";
    byte[] blob = concat(header.getBytes(), fileBytes);

    String sha1Hex = bytesToHex(sha1(blob));
    writeObject(sha1Hex, blob);
    return sha1Hex;
  }

  private static String writeTree(Path dirPath) throws IOException {
    File[] files = dirPath.toFile().listFiles();
    if (files == null) return null;

    // Sort entries lex order by name (Git requirement)
    Arrays.sort(files, Comparator.comparing(File::getName));

    ByteArrayOutputStream entries = new ByteArrayOutputStream();
    for (File f : files) {
      if (f.getName().equals(".git")) continue;

      if (f.isFile()) {
        String blobSha = writeBlob(f.toPath());
        byte[] shaBytes = hexToBytes(blobSha);
        String entryHeader = "100644 " + f.getName() + "\0";
        entries.write(entryHeader.getBytes());
        entries.write(shaBytes);
      } else if (f.isDirectory()) {
        String treeSha = writeTree(f.toPath());
        byte[] shaBytes = hexToBytes(treeSha);
        String entryHeader = "40000 " + f.getName() + "\0";
        entries.write(entryHeader.getBytes());
        entries.write(shaBytes);
      }
    }

    byte[] entryBytes = entries.toByteArray();
    String header = "tree " + entryBytes.length + "\0";
    byte[] tree = concat(header.getBytes(), entryBytes);

    String sha1Hex = bytesToHex(sha1(tree));
    writeObject(sha1Hex, tree);
    return sha1Hex;
  }

  private static byte[] hexToBytes(String hex) {
    byte[] result = new byte[20];
    for (int i = 0; i < 20; i++) {
      result[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
    }
    return result;
  }

}