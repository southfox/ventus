# Ventus Impact
**Weather intelligence for a better world.**

Status: product proposal / discovery. Not an implemented or validated safety product.

## Mission
Transform atmospheric knowledge into practical decisions that protect people, livelihoods and the environment. Ventus should answer not just "What will the weather be like?" but "What should I know, and what can I do, given the weather that is coming?"

## Foundation
Build on Ventus rather than replacing its forecast grid, graphs, location browser and overview. Existing capabilities discussed include Windguru forecasts, multiple models, worldwide locations and custom coordinates, hourly and multi-day forecasts, wind and gusts, direction, temperature, freezing level, precipitation, humidity, pressure, clouds, waves, and natural-language forecast insights. Exact code integration is to be verified.

## Impact areas
| Community | Decisions to support |
| --- | --- |
| Small farmers and nurseries | Frost preparedness, planting, irrigation and harvesting windows |
| Beekeepers | Planning hive inspections, moving colonies and harvesting |
| Mountain users | Route-specific weather exposure and changing conditions |
| Fishing and water users | Wind, gusts, direction and waves along planned activities |
| Rural communities and municipalities | Accessible official warnings and preparedness |
| Households and small organizations | Weather-dependent work and resource planning |

## Product pillars
### 1. Weather Windows (MVP)
Users choose a location, time horizon, required duration and editable weather constraints. Return contiguous forecast intervals meeting those criteria, explain which constraints exclude other intervals, and show the source data. Offer example activity profiles for beekeeping, gardening, kayaking and trekking, but do not present unvalidated thresholds as universal safety limits.

- Start with existing forecast data and location selection.
- Support custom temperature ranges, wind and gust limits, precipitation and daylight constraints.
- Compare windows across selected models and locations.
- Indicate incomplete, stale or conflicting data rather than treating it as favorable.
- Use explicit local time zones, units, model run times and forecast validity.
- Allow users to save a profile and optionally receive notifications when conditions or predictions change.
- Link every recommended interval to the existing grid, chart and detailed overview.

### 2. Forecast intelligence
Display model range and disagreement, model coverage, and changes between forecast runs. For example, when models disagree on gusts, show the range and how many exceed a user-defined threshold. Deterministic model counts are not calibrated probabilities; use proper ensemble statistics and historical verification before offering probability or confidence claims.

### 3. Ask Ventus
A conversational interface for questions such as:
- When can I inspect my hives this weekend?
- Which day has four consecutive hours without rain?
- Which of my saved locations has more suitable conditions?
- Has the forecast changed since yesterday?
- Why do these models disagree?

The LLM should explain structured results, not invent data or compute critical meteorological decisions. Keep quantitative rules deterministic, tested and auditable. Link explanations to their source forecast and assumptions.

### 4. Official warnings and community resilience
Integrate national meteorological authority warnings, beginning with Argentina's SMN, subject to verifying access and usage terms. Preserve the source, geographic area, issuance and expiry, severity and official instructions. Clearly distinguish official warnings from Ventus insights. Do not imply that missing warnings mean conditions are safe.

### 5. Ventus Community
Explore voluntary local observations (frost, rain, snow, wind, station data and photographs), with provenance, quality checks, moderation and privacy controls. Compare archived forecasts with observations where licensing permits. Investigate microclimate-specific model performance using sufficient quality-controlled data. Never treat unverified reports as official emergency information.

### 6. Ventus Explorer (future)
Connect terrain, elevation, route data and forecast sampling along routes. Explore camera-based geographic identification and AR overlays for mountains, weather and route context. Require specialist validation and additional data for avalanche, flood, marine and other life-critical risk assessment. Do not guarantee safe passage.

## Technical architecture
```mermaid
flowchart TD
    A[Windguru forecast provider] --> N[Normalized forecast data]
    B[Official warning providers] --> W[Warning service]
    C[Quality-controlled observations] --> V[Verification service]
    N --> E[Deterministic decision engine]
    V --> E
    E --> X[Weather windows and model comparison]
    W --> X
    X --> L[Grounded explanation layer]
    X --> U[Ventus UI and notifications]
    L --> U
```

Proposed tool interfaces (language-neutral; not existing implementations):
- getForecast(location, timeRange)
- compareModels(location, variable, timeRange)
- findWeatherWindows(location, constraints, duration)
- detectForecastChanges(location, previousRun)
- getOfficialWarnings(location)
- analyzeRouteWeather(route, departureTime)

Separate provider adapters, normalization, window evaluation, model comparison, notification scheduling and explanation. Preserve existing application architecture where practical; inspect the repository before implementation. Keep provider credentials server-side where applicable, never in published docs.

## Validation and public interest
Start with pilot groups in Patagonia: beekeepers, small agricultural producers/nurseries, and outdoor practitioners. Conduct interviews, compare results against actual observations and measure planning time, avoided unnecessary trips, earlier preparation, user comprehension, missed events and false alerts. Do not claim impact before measurement.

Provide essential warnings, basic forecasts, accessible explanations and basic planning free where feasible. Consider professional profiles, historical analysis, multi-location monitoring and organizational integrations for sustainable funding. Support Spanish and English, accessible interfaces, lightweight web access, and offline cached forecasts with clear timestamps.

## Safety, uncertainty and licensing
- Forecasts are estimates, not guarantees. Never label a weather window as inherently safe.
- Missing variables, insufficient model coverage and stale data must be explicit.
- Treat dangerous weather and activity hazards separately; consult relevant authorities and specialists.
- Use clear units, location-local time and timestamps.
- Review Windguru API terms before retention, redistribution, commercialization or derived products: https://www.windguru.cz/help.php?sec=apiterms
- Verify official warning sources and terms before integration.
- Protect user location and voluntary observation data; minimize collection.
- No new data license is asserted by this proposal.

## Roadmap (illustrative, not a delivery commitment)
1. Weather Windows: activity profiles, requirements, time windows and model comparison.
2. Ventus Intelligence: conversational tools, forecast change detection and opt-in notifications.
3. Ventus Impact: official warnings, frost monitoring and weather-dependent work planning.
4. Ventus Community: observations, station integration and historical verification.
5. Ventus Explorer: route forecasts, terrain and geospatial AR.

## Initial backlog
- [ ] Audit current forecast models, domain types, location handling, data freshness and provider terms.
- [ ] Interview pilot users and document concrete decision workflows.
- [ ] Define normalized forecast samples, units, timestamps, availability and provenance.
- [ ] Build and test a deterministic contiguous-window evaluator.
- [ ] Handle missing data, mixed time steps, DST/time zones, duration and threshold boundaries.
- [ ] Implement model disagreement and explain excluded intervals.
- [ ] Prototype Weather Windows UI integrated with existing location picker, grid and graphs.
- [ ] Validate activity profiles with domain experts and users.
- [ ] Establish accessible explanations and explicit uncertainty messaging.
- [ ] Add opt-in notifications with deduplication and user control.
- [ ] Run pilot and publish findings without personal data.

## Success criteria for first pilot
Users can specify an activity and constraints, find and inspect matching windows across a forecast horizon, see why alternatives failed, and understand uncertainty and source timestamps. The evaluator has reproducible tests, and no missing data is treated as a favorable condition.

## Further reading
- WMO Early Warnings for All: https://wmo.int/activities/early-warnings-all
- Argentina Servicio Meteorológico Nacional: https://www.smn.gob.ar/
- Windguru API terms: https://www.windguru.cz/help.php?sec=apiterms

These are starting points for verification, not evidence of a partnership or permission to redistribute data.
