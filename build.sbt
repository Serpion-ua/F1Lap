ThisBuild / version      := "0.1.0-SNAPSHOT"
ThisBuild / scalaVersion := "2.13.18"

Compile / run / fork := true

scalacOptions ++= Seq(
  "-deprecation",
  "-feature",
  "-unchecked",
  "-Xlint",
  "-Xfatal-warnings"
)

lazy val root = (project in file("."))
  .settings(
    name := "F1Lap"
  )

// -----------------------------------------------------------------------------
// Versions
// -----------------------------------------------------------------------------
lazy val V = new {
  // Compiler plugins
  val betterMonadicFor = "0.3.1"

  // Typelevel ecosystem
  val catsEffect       = "3.6.3"
  val log4cats         = "2.7.1"
  val munitCatsEffect  = "2.1.0"

  // fs2 ecosystem
  val fs2              = "3.12.2"
  val fs2Data          = "1.12.0"

  // Config / CLI / utilities
  val pureconfig       = "0.17.9"
  val caseAppCats      = "2.1.0"
  val enumeratum       = "1.9.2"

  // Logging backend
  val logbackClassic   = "1.5.25"
}

// -----------------------------------------------------------------------------
// Compiler plugin
// -----------------------------------------------------------------------------
addCompilerPlugin("com.olegpy" %% "better-monadic-for" % V.betterMonadicFor)

// -----------------------------------------------------------------------------
// Dependencies
// -----------------------------------------------------------------------------
libraryDependencies ++= Seq(
  // Typelevel
  "org.typelevel" %% "cats-effect"         % V.catsEffect,
  "org.typelevel" %% "log4cats-slf4j"      % V.log4cats,
  "org.typelevel" %% "munit-cats-effect"   % V.munitCatsEffect % Test,

  // Logging backend
  "ch.qos.logback" % "logback-classic"     % V.logbackClassic,

  // fs2
  "co.fs2"         %% "fs2-core"           % V.fs2,
  "co.fs2"         %% "fs2-io"             % V.fs2,

  // fs2-data
  "org.gnieh"      %% "fs2-data-csv"       % V.fs2Data,
  "org.gnieh"      %% "fs2-data-csv-generic" % V.fs2Data,

  // Utilities
  "com.beachape"   %% "enumeratum"         % V.enumeratum,

  // PureConfig
  "com.github.pureconfig" %% "pureconfig-core"       % V.pureconfig,
  "com.github.pureconfig" %% "pureconfig-generic"    % V.pureconfig,
  "com.github.pureconfig" %% "pureconfig-cats-effect"% V.pureconfig,

  // CLI
  "com.github.alexarchambault" %% "case-app-cats"    % V.caseAppCats
)