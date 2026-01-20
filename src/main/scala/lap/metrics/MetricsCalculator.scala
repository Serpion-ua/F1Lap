package lap.metrics

import lap.domain.DriverId
import lap.workflow.metrics.DriverState

trait MetricsCalculator {
  def calculate(driverId: DriverId, driverState: DriverState): DriverMetrics
}
