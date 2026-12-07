# F3 · AUDY Recommendation Engine Specification

This document details the architecture, business logic, algorithmic parameters, and mathematical thresholds implemented in [`com.audy.services.DiscoveryEngine`](file:///c:/MEXIQUE/POO/MusicOrientedProgramming_Uady/src/main/java/com/audy/services/DiscoveryEngine.java), satisfying requirements **RF-05**, **RF-06**, **RF-07**, **RF-08**, **RNF-03**, and **RNF-04**.

---

## 1. Genre-Based Discovery

AUDY retrieves genre information for the selected recording and uses Deezer's playlists and genre charts to find candidates. Deezer's artist radio and related artists supply additional candidates when the genre sources have too few eligible artists.

---

## 2. Recommendation Algorithm Workflow

```mermaid
flowchart TD
    A[Selected track] --> B[Resolve recording genres]
    B --> C[Search subgenre and genre playlists]
    C --> D{Enough eligible artists?}
    D -- Yes --> H[Select diverse tracks by style and popularity]
    D -- No --> E[Consult matching genre charts]
    E --> F{Enough eligible artists?}
    F -- Yes --> H
    F -- No --> G[Try artist radio and related artists as needed]
    G --> H
```

### Candidate Sources

The engine uses genre tags from the selected recording and supplements them with compatible album tags. It queries playlists for the subgenre and its broader genre in parallel when both are known. If the playlists supply too few eligible artists, the engine consults matching genre charts, then artist radio and related artists as needed. If genre metadata is unavailable, artist-based discovery provides a fallback.

### Deduplication and Artist Diversity (RNF-03)

The engine excludes the selected song and tracks already shown in the current search. It checks the provider track ID, normalized title and artist, and the recording's ISRC when available. Each batch tries one track per artist before allowing additional tracks by the same artist. **Buscar más** prioritizes compatible artists who have yet to appear in the current search. New searches also favor artists absent from recent batches when other candidates match the same style.

### Adaptive Popularity Filter (RF-07)
Rather than applying arbitrary static filters, AUDY dynamically calculates popularity bounds as a function of the reference track's popularity ($P \in [0, 100]$):

| Reference Category | Seed Condition | Lower Bound ($\text{minPop}$) | Upper Bound ($\text{maxPop}$) | Musical Discovery Objective |
|---|---|:---:|:---:|---|
| **Mainstream / Global Hit** | $P > 70$ | $30$ | $99$ | Balances top-tier peers while filtering out repetitive isolated mega-hits. |
| **Mid-Tier / Standard** | $30 \le P \le 70$ | $\max(10, P - 25)$ | $\min(95, P + 25)$ | Preserves the user's affinity zone with moderate exploration headroom. |
| **Underground / Niche** | $P < 30$ | $5$ | $65$ | Protects indie discovery from disproportionate commercial intrusion. |

### Subgenre and Genre Ranking

When the catalog provides enough distinct artists at both levels, the engine aims for seven specific matches and three broader matches per batch. Track or album genre tags take precedence over playlist membership. A playlist contributes evidence for a style when its title names that style and the track has compatible or missing genre tags. The engine uses the closest available matches to fill the batch and can return fewer than ten songs when the catalog is exhausted.

---

## 3. Algorithmic Verification

The automated test runner [`RequirementsVerification.java`](file:///c:/MEXIQUE/POO/MusicOrientedProgramming_Uady/src/main/java/com/audy/test/RequirementsVerification.java) executes automated regression tests covering:
- **RF-07**: Popularity threshold validation across mainstream (85), mid-tier (50), and underground (15) seeds.
- **RNF-03** — Reference exclusion, track deduplication, and artist diversity within and across batches.
- **RNF-04**: 300 ms debounce validation blocking concurrent bursts.
