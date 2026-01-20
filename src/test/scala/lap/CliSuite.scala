package lap

import cats.effect.IO
import fs2.io.file.Path
import munit.CatsEffectSuite

final class CliSuite extends CatsEffectSuite {

  private val baseConfig =
    ApplicationConfig(
      fileReader = FileReaderConfig(
        lapTimesPath = Some(Path("base-laps.csv")),
        pitStopsPath = Some(Path("base-pits.csv")),
        chunkSize = 64 * 1024
      ),
      workflow = WorkflowConfig(
        sharding = ShardingConfig(shardCount = 4, queueBound = 128)
      ),
      output = OutputConfig(
        count = 3,
        resultPath = Path("base-out.csv")
      )
    )

  test("Cli.parse parses all provided arguments") {
    val args = List(
      "--laps", "laps.csv",
      "--pits", "pits.csv",
      "--top", "5",
      "--out", "out.csv"
    )

    IO {
      val res = Cli.parse(args)

      assert(res.isRight)

      val opts = res.toOption.get
      assertEquals(opts.laps, Some(Path("laps.csv")))
      assertEquals(opts.pits, Some(Path("pits.csv")))
      assertEquals(opts.top, Some(5))
      assertEquals(opts.out, Some(Path("out.csv")))
    }
  }

  test("Cli.parse returns error on unknown arguments") {
    val args = List("--laps", "laps.csv", "--unknown", "x")

    IO {
      val res = Cli.parse(args)

      assert(res.isLeft)
      assert(res.left.toOption.get.isInstanceOf[Cli.IncorrectCliException])
      println(res.left.toOption.get.getMessage)
      assert(res.left.toOption.get.getMessage.contains("Unrecognized argument"))
    }
  }

  test("Cli.parse parses empty args into empty CliOptions") {
    IO {
      val res = Cli.parse(Nil)

      assert(res.isRight)

      val opts = res.toOption.get
      assertEquals(opts, CliOptions())
    }
  }

  test("Cli.applyCli overrides only provided fields") {
    IO {
      val cli = CliOptions(
        laps = Some(Path("cli-laps.csv")),
        pits = None,
        top = Some(10),
        out = Some(Path("cli-out.csv"))
      )

      val updated = Cli.applyCli(baseConfig, cli)

      assertEquals(updated.fileReader.lapTimesPath, Some(Path("cli-laps.csv")))
      assertEquals(updated.fileReader.pitStopsPath, baseConfig.fileReader.pitStopsPath)
      assertEquals(updated.fileReader.chunkSize, baseConfig.fileReader.chunkSize)

      assertEquals(updated.output.count, 10)
      assertEquals(updated.output.resultPath, Path("cli-out.csv"))

      assertEquals(updated.workflow, baseConfig.workflow)
    }
  }

  test("Cli.applyCli keeps base config when CLI options are empty") {
    IO {
      val updated = Cli.applyCli(baseConfig, CliOptions())

      assertEquals(updated, baseConfig)
    }
  }
}

