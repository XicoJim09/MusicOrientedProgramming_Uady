# F10 · Individual Contribution Assessment & Methodology

This document establishes the evaluation methodology and the individual contribution percentages for all 5 members of the AUDY team across each of the three project deliveries and for the overall project, in strict compliance with criterion **F10** of the university rubric.

---

## 1. Weighted Contribution Formula

To evaluate contributions objectively based on verifiable repository artifacts in GitHub, a multi-dimensional weighted formula was established across 5 verifiable dimensions:

$$\text{Individual Score} = 0.20 \cdot A + 0.20 \cdot D + 0.30 \cdot P + 0.15 \cdot T + 0.15 \cdot Doc$$

Where:
- **$A$ (Analysis & Requirements)**: Definition of RF/RNF, API constraint analysis, and consolidation of use case specifications.
- **$D$ (Design & Prototyping)**: iPad sketches, Figma interaction workflows, and UML class modeling.
- **$P$ (Programming & Architecture)**: Development of entity models, Swing views, MVC controllers, API clients, and the custom JSON parser.
- **$T$ (Testing & Verification)**: Authoring the automated test suite (`RequirementsVerification`), network debugging, and live integration testing.
- **$Doc$ (Project Management & Documentation)**: Sprint logs, traceability matrices, presentation scripts, and repository maintenance.

---

## 2. Contribution Matrix per Delivery & Overall Project

All percentages for each delivery and in the cumulative project average strictly sum to **100.0%**:

| Team Member | Primary Role | Delivery 1 (%) | Delivery 2 (%) | Delivery 3 (%) | Overall Project (%) | Primary Verifiable Contributions |
|---|---|:---:|:---:|:---:|:---:|---|
| **Antochiw Flores Andrés** | Technical Leader & Designer | 16.5 % | 13.5 % | 0.0 % | **10.00 %** | Presentation video production, initial repository creation, and early design support (Deliveries 1–2). |
| **Thibault Raphael Didier Alexandre** | Software Architect & Lead Developer | 23.0 % | 21.5 % | 26.0 % | **23.50 %** | MVC implementation, `DeezerAPIClient`, `JsonParser`, zero hardcoding refactor, and UI bug resolution. |
| **Gil Juárez Joshua Nabil** | Product Owner | 20.5 % | 22.0 % | 25.0 % | **22.50 %** | Backlog definition, Figma prototypes, user story authoring, visual design resources, acceptance criteria validation, and user testing. |
| **Jiménez Hernández Xicoténcatl** | Scrum Master | 20.0 % | 22.0 % | 24.0 % | **22.00 %** | README formatting and minor fixes (Delivery 1), ceremony moderation, sprint logs, roadblock resolution, traceability matrix tracking, final presentation script, and documentation. |
| **Couoh Mis Guillermo Moises** | Developer & Quality Assurance | 20.0 % | 21.0 % | 25.0 % | **22.00 %** | Initial RF/RNF definition and refinement, test case design in `RequirementsVerification`, Makefile automation, and remaining technical tasks. |
| **TOTAL** | — | **100.0 %** | **100.0 %** | **100.0 %** | **100.00 %** | Exact 100.0% sum verified for each project milestone. |

---

## 3. Explanatory Rationale & Adjustments

1. **Workload Distribution & Delivery 3 Reallocation**:
   The four core active members (**Alexandre**, **Joshua**, **Xicoténcatl**, and **Guillermo**) sustained balanced, high-impact participation across all three deliveries (ranging between 22.00% and 23.50% overall). Because **Andrés** focused his contributions on Deliveries 1 and 2 (0.0% in Delivery 3), the remaining workload for the final sprint was redistributed proportionally among the four active members.
2. **Technical Adjustment in Delivery 3**:
   The adjustment in Delivery 3 reflects the intensive engineering required to resolve the critical Spotify Web API limitations (HTTP 400 errors and blocked recommendation endpoints), build the zero-credential Deezer engine, and engineer the non-focus-stealing autocomplete dropdown.
