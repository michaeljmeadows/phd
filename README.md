## PhD Code

This is a repository for my academic coding work. The summary and full thesis can be found at [michaeljmeadows.com](https://www.michaeljmeadows.com).

### rd: The Relative Agreement/Disagreement Models

Built from Agent and Model classes, this contains the code required to replicate the simulations testing both the Relative Agreement and Relative Disagreement models examined in the course of my thesis.

#### Running it

You need a Java Development Kit (version 8 or later).

```
javac -d build rd/*.java
java -cp build ModelTest
java -cp build Model
```

The second line runs the tests. The third runs the full default simulation, which is long: 17 x 17 pairs of values, with 100 samples of 500,000 interactions each. For a quick try:

```
java -cp build Model SAMPLES=5 INTERACTIONS=50000 MIU_RA=0.05
```

#### Settings

Add any of these to the end of the command as `NAME=value`.

| Name | Default | Meaning |
| --- | --- | --- |
| `N` | 200 | Number of agents |
| `PE` | 0 | Proportion of agents who start as extremists |
| `NE_U` | random | Starting uncertainty of everyone else: `random`, or one value from 0.001 to 2 |
| `WITH_RD` | true | `true` for Relative Disagreement, `false` for Relative Agreement only |
| `LAMBDA` | 0.4 | Probability that a disagreement has an effect |
| `MIU_RA` | 0 to 0.8 | Strength of agreement. Give one value to skip the sweep |
| `MIU_RD` | 0 to 0.8 | Strength of disagreement. Give one value to skip the sweep |
| `M` | same as `N` | Links made by each new agent. The default connects everyone to everyone |
| `MIU_KE` | 0 | Clustering: probability of linking to any well-connected agent, not a currently active one |
| `SAMPLES` | 100 | Simulations per pair of values |
| `INTERACTIONS` | 500000 | Interactions per simulation |
| `SEED` | random | Starting point for the random numbers. The same seed and settings give the same results |

With `NE_U=random`, each uncertainty is a random number from 0.2 to 2 plus another from 0 to 1, limited to 2. This makes most agents fairly uncertain.

#### Results

Two tab-separated tables are saved in the current folder, with `MIU_RA` down the side and `MIU_RD` along the top. `yv` holds the mean y-value and `ys` its standard deviation. The file names contain every setting, including the seed. The tables are saved after each pair of values, and pairs still to be simulated show as `NaN`.

#### Notes

- Opinions are kept between -1 and 1, and uncertainties between 0.001 and 2.
- The standard error of each mean is its `ys` value divided by the square root of `SAMPLES`.

#### Versions

**v2.0.0**

- Settings are given on the command line.
- Runs can be repeated using a seed.
- Results are saved after each pair of values, with labelled rows and columns, and file names that include the settings.
- The `MIU_RA` and `MIU_RD` sweeps include 0.8.
- Initial extremists are selected at random from all agents.
- Each pair of agents is linked at most once when clustering.
- Uncertainty is recorded at every interaction, alongside opinion, and used to colour the trajectory plots.
- Tests are included.
- The `LICENSE` file contains the CDDL.

**v1.0.0**

- The original thesis code.

## License

All coding produced during my PhD is open-source and licensed under the [Common Development and Distribution License](https://opensource.org/licenses/CDDL-1.0)
