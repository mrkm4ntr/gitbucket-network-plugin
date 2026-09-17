package mrkm4ntr.gitbucket.network.controller

import java.io.File
import java.nio.file.{FileVisitResult, Files, Path, SimpleFileVisitor}
import java.nio.file.attribute.BasicFileAttributes
import java.util.Date

import gitbucket.core.controller.Context
import gitbucket.core.model.Profile.profile.blockingApi.Session
import gitbucket.core.model.{Account, Repository, RepositoryOptions}
import gitbucket.core.service.RepositoryService.RepositoryInfo
import gitbucket.core.service.SystemSettingsService.{BasicBehavior, SystemSettings}
import gitbucket.core.util.Directory
import org.eclipse.jgit.api.Git
import org.mockito.Mockito._
import org.scalatra.test.scalatest.ScalatraFunSuite

/**
 * Exercises NetworkControllerBase's `/network/commits` route through the real HTTP path.
 *
 * getRepository(...) and getAccountByMailAddressFromCache(...) are overridden per-test to
 * avoid touching the database: the repository comes from a hand-built RepositoryInfo backed
 * by a real on-disk git repository, and commit-author lookups just report "no matching
 * account" so avatar URLs fall back to the Gravatar branch. That's safe here because the
 * test repository is public: RepositoryService.isReadable(...) short circuits on
 * `!repository.isPrivate` before it ever needs an implicit Slick Session.
 */
class NetworkControllerSpec extends ScalatraFunSuite {

  private def buildContext(): Context = {
    val basicBehavior = mock(classOf[BasicBehavior])
    when(basicBehavior.gravatar).thenReturn(true)

    val settings = mock(classOf[SystemSettings])
    when(settings.basicBehavior).thenReturn(basicBehavior)

    val context = mock(classOf[Context])
    when(context.path).thenReturn("")
    when(context.loginAccount).thenReturn(None)
    when(context.settings).thenReturn(settings)
    context
  }

  private def buildRepositoryInfo(owner: String, name: String, defaultBranch: String, branches: Seq[String]): RepositoryInfo = {
    val model = Repository(
      userName = owner,
      repositoryName = name,
      isPrivate = false,
      description = None,
      defaultBranch = defaultBranch,
      registeredDate = new Date(),
      updatedDate = new Date(),
      lastActivityDate = new Date(),
      originUserName = None,
      originRepositoryName = None,
      parentUserName = None,
      parentRepositoryName = None,
      options = RepositoryOptions(
        issuesOption = "DISABLE",
        externalIssuesUrl = None,
        wikiOption = "DISABLE",
        externalWikiUrl = None,
        allowFork = false,
        mergeOptions = "merge-commit,squash,rebase",
        defaultMergeOption = "merge-commit",
        safeMode = false
      )
    )
    RepositoryInfo(
      owner = owner,
      name = name,
      repository = model,
      issueCount = 0,
      pullCount = 0,
      forkedCount = 0,
      milestoneCount = 0,
      branchList = branches,
      tags = Nil,
      managers = Nil
    )
  }

  /** Recursively deletes a directory tree, tolerating a path that doesn't exist. */
  private def deleteRecursively(path: Path): Unit = {
    if (Files.exists(path)) {
      Files.walkFileTree(
        path,
        new SimpleFileVisitor[Path] {
          override def visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult = {
            Files.delete(file)
            FileVisitResult.CONTINUE
          }
          override def postVisitDirectory(dir: Path, exc: java.io.IOException): FileVisitResult = {
            Files.delete(dir)
            FileVisitResult.CONTINUE
          }
        }
      )
    }
  }

  /** Creates a real git repository on disk with two branches, at the exact path NetworkController will look for it. */
  private def initTestRepository(owner: String, name: String, defaultBranch: String): Unit = {
    val dir = Directory.getRepositoryDir(owner, name)
    // The sbt target directory (where -Dgitbucket.home points) persists across test runs,
    // so a leftover repo from a previous run must be cleared before rebuilding it.
    deleteRecursively(dir.toPath)
    dir.getParentFile.mkdirs()
    val git = Git.init().setDirectory(dir).setInitialBranch(defaultBranch).call()
    try {
      def addFile(path: String, content: String): Unit = {
        val file = new File(dir, path)
        file.getParentFile.mkdirs()
        Files.write(file.toPath, content.getBytes("UTF-8"))
        git.add().addFilepattern(path).call()
      }
      def commit(message: String): Unit =
        git.commit().setMessage(message).setAuthor("tester", "tester@example.com").call()

      addFile("README.md", "hello")
      commit("initial commit")
      addFile("README.md", "hello again")
      commit("second commit")

      git.checkout().setCreateBranch(true).setName("feature").call()
      addFile("feature.txt", "feature work")
      commit("feature commit")
      git.checkout().setName(defaultBranch).call()
    } finally {
      git.close()
    }
  }

  initTestRepository("owner", "repo", "main")

  addFilter(
    new NetworkController {
      override def getRepository(userName: String, repositoryName: String)(implicit s: Session): Option[RepositoryInfo] =
        if (userName == "owner" && repositoryName == "repo") {
          Some(buildRepositoryInfo("owner", "repo", "main", Seq("main", "feature")))
        } else {
          None
        }
      override def getAccountByMailAddressFromCache(mailAddress: String)(implicit context: Context): Option[Account] = None
      override implicit def context: Context = buildContext()
    },
    "/*"
  )

  test("lists commits on the default branch") {
    get("/owner/repo/network/commits") {
      status should equal(200)
      body should include(""""message":"second commit"""")
      body should include(""""message":"initial commit"""")
      body should not include """"message":"feature commit""""
      body should include(""""currentBranch":"main"""")
    }
  }

  test("lists commits across all branches when all=1") {
    get("/owner/repo/network/commits", "all" -> "1") {
      status should equal(200)
      body should include(""""message":"feature commit"""")
      body should include(""""all":"1"""")
    }
  }

  test("lists commits on an explicitly selected branch") {
    get("/owner/repo/network/commits", "branch" -> "feature") {
      status should equal(200)
      body should include(""""message":"feature commit"""")
      body should include(""""currentBranch":"feature"""")
    }
  }

  test("falls back to the default count instead of failing on a non-numeric count") {
    get("/owner/repo/network/commits", "count" -> "not-a-number") {
      status should equal(200)
      body should include(""""message":"second commit"""")
    }
  }

  test("falls back to the default count instead of failing on a negative count") {
    get("/owner/repo/network/commits", "count" -> "-5") {
      status should equal(200)
    }
  }

  test("ignores counts above the maximum instead of building an unbounded graph") {
    get("/owner/repo/network/commits", "count" -> "999999999") {
      status should equal(200)
      body should include(""""message":"second commit"""")
    }
  }

  // parseCount is pure, so its boundary behavior (including the raised 10000 ceiling) is
  // checked directly rather than by generating thousands of real commits through JGit/HTTP.
  test("parseCount clamps and falls back without needing a real request") {
    val controller = new NetworkController {
      override implicit def context: Context = buildContext()
    }
    assert(controller.parseCount(None) === 100)
    assert(controller.parseCount(Some("not-a-number")) === 100)
    assert(controller.parseCount(Some("-5")) === 100)
    assert(controller.parseCount(Some("0")) === 100)
    assert(controller.parseCount(Some("1")) === 1)
    assert(controller.parseCount(Some("5000")) === 5000)
    assert(controller.parseCount(Some("10000")) === 10000)
    assert(controller.parseCount(Some("10001")) === 100)
  }

  // Not covered here: requests for a repository getRepository() doesn't know about. That path
  // renders GitBucket's shared HTML error page (ReferrerAuthenticator -> NotFound() -> the core
  // `main`/`error` Twirl templates), which needs a fully populated SystemSettings/Context to
  // avoid NPEs in layout code that has nothing to do with this plugin - it's exercised by
  // GitBucket core's own test suite, not something worth re-mocking here.
}
