set -e # Exit early if any commands fail

# - Edit this to change how your program compiles locally
(
  cd "$(dirname "$0")" # Ensure compile steps are run within the repository directory
  mvn -q -B package -Ddir=/tmp/codecrafters-build-git-java
)

# - Edit this to change how your program runs locally
exec java -jar /tmp/codecrafters-build-git-java/codecrafters-git.jar "$@"