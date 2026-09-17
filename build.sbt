val Organization = "com.github.mrkm4ntr"
val Name = "gitbucket-network-plugin"
val Version = "1.9.2"

lazy val root = (project in file(".")).enablePlugins(SbtTwirl)

organization := Organization
name := Name
version := Version
scalaVersion := "2.13.1"
gitbucketVersion := "4.38.0"

resolvers ++= Seq(
  Resolver.jcenterRepo
)

scalacOptions := Seq("-deprecation", "-feature", "-language:postfixOps")

// Matches the Scalatra version GitBucket 4.38.0 itself depends on.
val ScalatraVersion = "2.8.2"

libraryDependencies ++= Seq(
  "org.scalatest" %% "scalatest-funsuite" % "3.2.19" % "test",
  "org.scalatra" %% "scalatra-scalatest" % ScalatraVersion % "test",
  "org.mockito" % "mockito-core" % "4.7.0" % "test"
)

// Forked so -Dgitbucket.home is set before gitbucket.core.util.Directory is ever touched,
// pointing repository lookups at a disposable on-disk test home instead of the real one.
Test / fork := true
Test / javaOptions += s"-Dgitbucket.home=${(Test / target).value / "gitbucket-home"}"
