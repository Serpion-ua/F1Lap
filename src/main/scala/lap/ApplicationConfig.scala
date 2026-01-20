package lap

import fs2.io.file.Path
import pureconfig.ConfigReader

final case class ApplicationConfig(
    fileReader: FileReaderConfig,
    workflow: WorkflowConfig,
    output: OutputConfig
)

final case class FileReaderConfig(
    lapTimesPath: Option[Path],
    pitStopsPath: Option[Path],
    chunkSize: Int
)

final case class WorkflowConfig(sharding: ShardingConfig)

final case class ShardingConfig(
    shardCount: Int,
    queueBound: Int
)

final case class OutputConfig(
    count: Int,
    resultPath: Path
)

object ConfigReaders {
  implicit val fs2PathReader: ConfigReader[Path] =
    ConfigReader[String].map(Path(_))
}
