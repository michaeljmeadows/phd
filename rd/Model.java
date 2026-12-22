/**
*	Model.java
*
*	@author Michael Meadows
*	@version 3.0
*/

import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.*;

public class Model {

	//===== GLOBALS ===========================================================
	
	public static Random random = new Random();	
	
	// Fixed parameters
	public static final double E_OP_BOUND = 0.8;
	public static final double E_U = 0.1;
	public static final double NE_U_MIN = 0.2;
	public static final double NE_U_MAX = 2.0;
	public static final double MIU_MAX = 0.8;
	public static final int MIU_STEPS = 16;
	
	// Settings, given on the command line as NAME=value. See configure() for 
	// the defaults.
	public static long SEED;
	public static int SAMPLES;
	public static int INTERACTIONS;
	
	// Opinion Dynamics settings
	public static int N;
	public static boolean WITH_RD;
	public static double PE;
	public static double NE_U;
	public static boolean NE_U_RANDOMISED;
	public static double LAMBDA;
	public static double [] MIU_RA_VALUES;
	public static double [] MIU_RD_VALUES;
	
	// Clustering settings
	public static int M;
	public static double MIU_KE; 
	
	// Values currently being simulated
	public static double MIU_RA;
	public static double MIU_RD;

	//===== MAIN ==============================================================
	
	public static void main (String [] args) {
	
		try {
			configure(args);
			run();
		} catch (IllegalArgumentException e) {
			System.err.println("Error: " + e.getMessage());
			System.exit(1);
		} catch (IOException e) {
			System.err.println("Error: could not save the results: " + e);
			System.exit(1);
		}
		
	} // main
	
	// Simulates every MIU_RA and MIU_RD pair, saving after each one.
	public static void run () throws IOException {
	
		double [][] yv = new double[MIU_RA_VALUES.length][MIU_RD_VALUES.length];
		double [][] ys = new double[MIU_RA_VALUES.length][MIU_RD_VALUES.length];
		// Pairs that haven't been simulated yet are saved as NaN.
		for (int i = 0; i < yv.length; i++) {
			Arrays.fill(yv[i], Double.NaN);
			Arrays.fill(ys[i], Double.NaN);
		}
		
		String name = describeSettings();
		System.out.println(name);
		// Save straight away, to find any problem before the long wait.
		saveResults(name, yv, ys);
		
		double [] y = new double[SAMPLES];
		
		for (int miu_ra = 0; miu_ra < MIU_RA_VALUES.length; miu_ra++) {
			MIU_RA = MIU_RA_VALUES[miu_ra];
			for (int miu_rd = 0; miu_rd < MIU_RD_VALUES.length; miu_rd++) {
				MIU_RD = MIU_RD_VALUES[miu_rd];
				System.out.println("MIU_RA: " + label(MIU_RA) + " MIU_RD: " + label(MIU_RD));
				
				for (int sample = 0; sample < SAMPLES; sample++)
					y[sample] = calculateY(simulate());
				
				// Mean and (population) standard deviation.
				double yCounter = 0.0;
				for (int i = 0; i < y.length; i++)
					yCounter += y[i];
				yv[miu_ra][miu_rd] = yCounter / (double)y.length;
				yCounter = 0.0;
				for (int i = 0; i < y.length; i++)
					yCounter += (y[i] - yv[miu_ra][miu_rd]) * (y[i] - yv[miu_ra][miu_rd]);
				ys[miu_ra][miu_rd] = Math.sqrt(yCounter / (double)y.length);
				
				saveResults(name, yv, ys);
			}
		}
		
	} // run
	
	// Runs one simulation with the current settings, and returns its agents.
	public static List<Agent> simulate () {
	
		Agent [] a = new Agent[N];
		for (int i = 0; i < a.length; i++)
			a[i] = new Agent(i, 0.0, 0.0);
		List<Agent> agentList = setOpinions(cluster(a, M));
		
		for (int interaction = 0; interaction < INTERACTIONS; interaction++) {
			// Pick a random agent and random neighbour.
			Agent a1 = agentList.get(random.nextInt(N));
			Agent a2 = a1.getNeighbour(random.nextInt(a1.getNumberOfNeighbours()));
			interact(a1, a2);
		}
		return agentList;
		
	} // simulate
	
	private static void saveResults (String name, double [][] yv, double [][] ys) throws IOException {
		outputAreaGraph(name + " yv.txt", MIU_RD_VALUES, MIU_RA_VALUES, yv);
		outputAreaGraph(name + " ys.txt", MIU_RD_VALUES, MIU_RA_VALUES, ys);
	} // saveResults
	
	//===== SETTINGS ==========================================================
	
	// Resets every setting to its default, then applies any NAME=value given.
	public static void configure (String [] args) {
	
		SEED = new Random().nextLong();
		SAMPLES = 100;
		INTERACTIONS = 500000;
		N = 200;
		WITH_RD = true;
		PE = 0.0; // No initial extremists.
		NE_U = Double.NaN; // Only used when not randomised.
		NE_U_RANDOMISED = true;
		LAMBDA = 0.4;
		MIU_RA_VALUES = miuSweep();
		MIU_RD_VALUES = miuSweep();
		MIU_KE = 0.0;
		boolean mGiven = false, miuRDGiven = false;
		
		for (int i = 0; i < args.length; i++) {
			int equals = args[i].indexOf('=');
			if (equals < 0)
				throw new IllegalArgumentException("settings look like NAME=value, but got: " + args[i]);
			String name = args[i].substring(0, equals);
			String value = args[i].substring(equals + 1);
			try {
				switch (name) {
					case "SEED": SEED = Long.parseLong(value); break;
					case "SAMPLES": SAMPLES = Integer.parseInt(value); break;
					case "INTERACTIONS": INTERACTIONS = Integer.parseInt(value); break;
					case "N": N = Integer.parseInt(value); break;
					case "M": M = Integer.parseInt(value); mGiven = true; break;
					case "PE": PE = Double.parseDouble(value); break;
					case "NE_U": 
						NE_U_RANDOMISED = value.equals("random");
						NE_U = NE_U_RANDOMISED ? Double.NaN : Double.parseDouble(value);
						break;
					case "LAMBDA": LAMBDA = Double.parseDouble(value); break;
					case "MIU_KE": MIU_KE = Double.parseDouble(value); break;
					case "MIU_RA": MIU_RA_VALUES = new double [] { Double.parseDouble(value) }; break;
					case "MIU_RD": MIU_RD_VALUES = new double [] { Double.parseDouble(value) }; miuRDGiven = true; break;
					case "WITH_RD": 
						if (!value.equals("true") && !value.equals("false"))
							throw new IllegalArgumentException("WITH_RD must be true or false.");
						WITH_RD = value.equals("true"); 
						break;
					default: throw new IllegalArgumentException("unknown setting: " + name);
				}
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException(name + " has an invalid value: " + value);
			}
		}
		
		if (!mGiven)
			M = N; // Everyone is connected to everyone.
		if (!WITH_RD) {
			if (miuRDGiven)
				throw new IllegalArgumentException("MIU_RD has no effect when WITH_RD=false.");
			MIU_RD_VALUES = new double [] { 0.0 };
		}
		
		checkRange("SAMPLES", SAMPLES, 1, Integer.MAX_VALUE);
		checkRange("INTERACTIONS", INTERACTIONS, 0, Integer.MAX_VALUE);
		checkRange("N", N, 2, Integer.MAX_VALUE);
		checkRange("M", M, 2, N);
		checkRange("PE", PE, 0.0, 1.0);
		if (numberOfExtremists() >= N)
			throw new IllegalArgumentException("PE must leave at least one agent who isn't an extremist.");
		if (!NE_U_RANDOMISED)
			checkRange("NE_U", NE_U, Agent.UNCERTAINTY_MIN, Agent.UNCERTAINTY_MAX);
		checkRange("LAMBDA", LAMBDA, 0.0, 1.0);
		checkRange("MIU_KE", MIU_KE, 0.0, 1.0);
		for (double miu : MIU_RA_VALUES)
			checkRange("MIU_RA", miu, 0.0, 1.0);
		for (double miu : MIU_RD_VALUES)
			checkRange("MIU_RD", miu, 0.0, 1.0);
		
		random = new Random(SEED);
		
	} // configure
	
	// Written this way round so that NaN is refused too.
	private static void checkRange (String name, double value, double min, double max) {
		if (!(value >= min && value <= max))
			throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ", but got: " + value);
	} // checkRange
	
	// 0.0 to MIU_MAX inclusive.
	private static double [] miuSweep () {
		double [] values = new double[MIU_STEPS + 1];
		for (int i = 0; i < values.length; i++)
			values[i] = (MIU_MAX / (double)MIU_STEPS) * (double)i;
		return values;
	} // miuSweep
	
	// Every setting, used to name the results so that different runs can't 
	// overwrite each other.
	public static String describeSettings () {
		String s = "N=" + N + " M=" + M + " MIU_KE=" + MIU_KE + " PE=" + PE;
		s += " NE_U=" + (NE_U_RANDOMISED ? "random" : String.valueOf(NE_U));
		s += " WITH_RD=" + WITH_RD + " LAMBDA=" + LAMBDA;
		if (MIU_RA_VALUES.length == 1)
			s += " MIU_RA=" + MIU_RA_VALUES[0];
		if (WITH_RD && MIU_RD_VALUES.length == 1)
			s += " MIU_RD=" + MIU_RD_VALUES[0];
		return s + " SAMPLES=" + SAMPLES + " INTERACTIONS=" + INTERACTIONS + " SEED=" + SEED;
	} // describeSettings
	
	//===== CLUSTERING ========================================================
	
	// Takes an array of agents, and returns them as a list with neighbours 
	// defined by the clustering parameters.
	public static List<Agent> cluster (Agent [] a, int m) {
	
		// Generate completely connected graph of size m.
		for (int i = 0; i < m; i++)
			for(int j = 0; j < m; j++)
				if (i != j)
					a[i].addNeighbour(a[j]);
		
		// Define Neighbours.
		for (int i = m; i < a.length; i++) {
			// Stage 1.
			for (int j = 0; j < m; j++) {
				boolean linked = false;
				if (MIU_KE < random.nextDouble()) {
					// Find jth active node.
					int k, counter = 0;
					for (k = 0; k < a.length; k++) {					
						if (a[k].isActive())
							if (counter == j)
								break;
							else
								counter++;
					}					
					if (!a[i].hasNeighbour(a[k])) {
						a[k].addNeighbour(a[i]);
						a[i].addNeighbour(a[k]);
						linked = true;
					}
				}
				// Otherwise (or if already linked to that active node), pick a
				// new neighbour with probability proportional to its degree.
				if (!linked) {
					int counter = 0;
					for (int k = 0; k < i; k++) 
						counter += a[k].getNumberOfNeighbours();
					int [] neighbours = new int[counter];
					counter = 0;
					for (int k = 0; k < i; k++)
						for (int l = 0; l < a[k].getNumberOfNeighbours(); l++) {
							neighbours[counter] = a[k].getNeighbour(l).getID();
							counter++;
						}
					int target;
					boolean valid;
					do {
						valid = true;
						target = neighbours[random.nextInt(neighbours.length)];
						if (target == i) // Can't be its own neighbour.
							valid = false;
						for (int k = 0; k < a[i].getNumberOfNeighbours(); k++)
							if (target == a[i].getNeighbour(k).getID())
								valid = false;
					} while(!valid);
					
					a[target].addNeighbour(a[i]);
					a[i].addNeighbour(a[target]);
				}
			}
			
			// Stage 2 (Done in Agent constructor).
			// Stage 3.
			double normalisation = 0.0;
			for (int j = 0; j < i; j++)
				if (a[j].isActive())
					normalisation += 1.0 / a[j].getNumberOfNeighbours();
			normalisation = 1.0 / normalisation;
			
			double draw = random.nextDouble();
			for (int j = 0; j < i; j++) {
				if (a[j].isActive()) {
					draw -= (normalisation * (1.0 / a[j].getNumberOfNeighbours()));
					if (draw <= 0.0) {
						a[j].setActive(false);
						break;
					}
				}
			}
		}
		
		// Put the agents into a list and return.
		List<Agent> l = new ArrayList<Agent>();
		for (int i = 0; i < a.length; i++)
			l.add(a[i]);
		return l;

	} // cluster
	
	//===== SEEDING ===========================================================
	
	// Takes list of clustered agents, and returns them as a list with random 
	// opinions, and either random or fixed (NE_U) uncertainties.
	public static List<Agent> setOpinions (List<Agent> a) {
		
		double r = 0.0;
		// Set agents as moderate.
		for (int i = 0; i < a.size(); i++) {
			r = (random.nextDouble() * (E_OP_BOUND * 2)) - E_OP_BOUND;
			a.get(i).setInitialOpinion(r);
			if (NE_U_RANDOMISED) {
				r = (random.nextDouble() * (NE_U_MAX - NE_U_MIN)) + NE_U_MIN;
				r += random.nextDouble();
				if (r > 2.0)
					r = 2.0;
			} else {
				r = NE_U;
			}
			a.get(i).setInitialUncertainty(r);
		}
		// Adjust a proportion of agents to be extremist. They are picked at 
		// random from all agents.
		int exAgents = numberOfExtremists();
		List<Agent> shuffled = new ArrayList<Agent>(a);
		if (exAgents > 0)
			Collections.shuffle(shuffled, random);
		for (int i = 0; i < exAgents; i++) {
			do {
				r = random.nextDouble();
			} while (r < E_OP_BOUND); 
			if (0 == i % 2) {
				r *= -1; // Split the extremists as both +1 and -1.
			}
			shuffled.get(i).makeExtremist(r);
		}
		
		return a;
	} // setOpinions
	
	// Rounds down. The small addition allows for floating point rounding, as 
	// 0.29 * 100 is stored as 28.999...
	public static int numberOfExtremists () {
		return (int) (((double)N * PE) + 1e-9);
	} // numberOfExtremists
	
	//===== INTERACTION =======================================================
	
	// Handles the complete interaction between two agents.
	public static void interact (Agent Ai, Agent Aj) {
			
		double Xi = Ai.getOpinion();
		double Xj = Aj.getOpinion();				
		double Ui = Ai.getUncertainty();
		double Uj = Aj.getUncertainty();

		// Hij == Hji.  Therefore, H.
		double H = Math.min(Xj + Uj, Xi + Ui) - Math.max(Xj - Uj, Xi - Ui);
		double RAji = (H / Uj) - 1.0;
		double RAij = (H / Ui) - 1.0;
		// Gij == Gji.  Therefore, G. (G = H*-1). // Only used in RD.
		double G = Math.max(Xj - Uj, Xi - Ui) - Math.min(Xj + Uj, Xi + Ui);
		double RDji = (G / Uj) - 1.0;
		double RDij = (G / Ui) - 1.0;

		// Update
		boolean rdupdate = random.nextDouble() < LAMBDA;
		if (H > Uj) {
			Ai.setOpinion( Xi + (MIU_RA * RAji * (Xj - Xi)) );
			Ai.setUncertainty( Ui + (MIU_RA * RAji * (Uj - Ui)) );
		} else {
			if (WITH_RD && G > Uj && rdupdate) {
				Ai.setOpinion( Xi - (MIU_RD * RDji * (Xj - Xi)) );
				Ai.setUncertainty( Ui + (MIU_RD * RDji * (Uj - Ui)) );
			} else { 
				Ai.setOpinion(Xi); // For history.
				Ai.setUncertainty(Ui);
			}
		}
		if (H > Ui) {
			Aj.setOpinion( Xj + (MIU_RA * RAij * (Xi - Xj)) );
			Aj.setUncertainty( Uj + (MIU_RA * RAij * (Ui - Uj)) );
		} else {
			if (WITH_RD && G > Ui && rdupdate) {
				Aj.setOpinion( Xj - (MIU_RD * RDij * (Xi - Xj)) );
				Aj.setUncertainty( Uj + (MIU_RD * RDij * (Ui - Uj)) );
			} else { 
				Aj.setOpinion(Xj); // For history.
				Aj.setUncertainty(Uj);
			}
		}
		
	} // interact
	
	//===== TOOLS =============================================================

	// Calculates the y-value from a give agent list.
	public static double calculateY (List<Agent> a) {
	
		int newPosEx = 0;
		int newNegEx = 0;
		int numberOfExtremists = 0;
		for (int i = 0; i < a.size(); i++) {
			if ( !a.get(i).wasInitExtreme() ) { // Don't count original extremists.
				if ( a.get(i).getOpinion() > E_OP_BOUND)
					newPosEx++;
				if ( a.get(i).getOpinion() < -E_OP_BOUND)
					newNegEx++;
			} else {
				numberOfExtremists++;
			}
		}	
		
		double pplus = (double)newPosEx / (double)(N - numberOfExtremists);
		double pminus = (double)newNegEx / (double)(N - numberOfExtremists);
		return (pplus * pplus) + (pminus * pminus);
		
	} // calculateY
	
	//===== OUTPUTTING ========================================================

	// Iterates through each agent and prints their history.  For assessing 
	// individual runs.
	public static void outputTrajectories (String s, List<Agent> l) throws IOException {
	
		try (BufferedWriter b = new BufferedWriter(new FileWriter(s))) {

			int maxLength = -1;
			for (int i = 0; i < l.size(); i++)
				if (l.get(i).getNumberOfOpinions() > maxLength)
					maxLength = l.get(i).getNumberOfOpinions();
			Agent a;
			for (int i = 0; i < l.size(); i++) {
				a = l.get(i);
				b.write("Agent " + (a.getID()) + "\t");
				for (int j = 0; j < a.getNumberOfOpinions(); j++)
					b.write(a.getOpinion(j) + "\t");
				// "Square off" the right side of the table.
				for (int k = a.getNumberOfOpinions(); k < maxLength; k++)
					b.write(a.getOpinion() + "\t");
				b.newLine();
			}
		}
		
	} // outputTrajectories

	// Draws each agent's history to PNG file s, coloured by uncertainty.
	public static void outputDeffuantTrajectories (String s, List<Agent> l) throws IOException {

		int width = -1;
		for (int i = 0; i < l.size(); i++)
			if (l.get(i).getNumberOfOpinions() > width)
				width = l.get(i).getNumberOfOpinions();
				
		int updates[][] = new int[201][width];
		for(int i = 0; i < updates.length; i++)
			for(int j = 0; j < updates[i].length; j++)
				updates[i][j] = 0;
		BufferedImage graph = new BufferedImage(width, 201, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 201; y++)
			for (int x = 0; x < width; x++)
				graph.setRGB(x, y, generateColour(255,255,255));
		Agent a;
		double op, u;
		op = 0.0;
		u = 0.0;
		for (int i = 0; i < l.size(); i++) {
			a = l.get(i);
			int currentY = 0;
			int prevY = convertOpToY(a.getOpinion(0));
			double uncertainty = 0;
			for (int j = 0; j < width; j++) {
				if (j < a.getNumberOfOpinions()) {
					currentY = convertOpToY(a.getOpinion(j));
					uncertainty = a.getUncertainty(j);
				}
					
				if (prevY < currentY) {
					do {
						prevY++;
						graph = updateRGB(graph, j, prevY, uncertainty);
					} while (prevY < currentY - 1);
				}
				if (prevY > currentY) {
					do {
						prevY--;
						graph = updateRGB(graph, j, prevY, uncertainty);
					} while (prevY > currentY + 1);
				}
				graph = updateRGB(graph, j, currentY, uncertainty);
				prevY = currentY;
			}
		}				
		if (!ImageIO.write(graph, "PNG", new File(s)))
			throw new IOException("Could not write " + s);
		
	} // outputDeffuantTrajectories
	public static int generateColour(int r, int g, int b) {
		return ((r << 16) | (g << 8) | b);
	} // generateColour
	public static int convertOpToY(double o) {
		o = o * 100;
		int hardO = (int)o;
		hardO = (hardO - 100) * -1;
		return hardO;
	} // convertOpToY
	public static BufferedImage updateRGB(BufferedImage bi, int x, int y, double u) {
		double uncertaintyMax = 0.5;
		double uncertaintyHalf = uncertaintyMax / 2.0;
		double uncertaintyEdge = uncertaintyHalf / 3.0;
		int r, g;
		double modifier = 255.0;
		if (u >= uncertaintyHalf) {
			g = 255;
		} else {
			if (u < uncertaintyEdge) {
				g = 0;
			} else {
				g = (int)(((u - uncertaintyEdge) / (uncertaintyHalf - uncertaintyEdge)) * modifier);
			}
		}	
		if (u <= uncertaintyHalf) {
			r = 255;
		} else {
			if (u > uncertaintyMax - uncertaintyEdge) {
				r = 0;
			} else {
				r = 255 - (int)(((u - uncertaintyHalf) / (uncertaintyHalf - uncertaintyEdge)) * modifier);
			}
		}
		bi.setRGB(x, y, generateColour(r,g,0));
		return bi;
	} // updateRGB
	
	// Outputs given y-values to file s, with labelled rows and columns:
	//
	// yAxis \ xAxis	xAxis[0]	xAxis[1]	...
	// yAxis[0]			x			x
	// yAxis[1]			x			x
	//
	// The data goes to a temporary file first, so a crash part way through can't
	// damage results that have already been saved.
	public static void outputAreaGraph(String s, double [] xAxis, double [] yAxis, double y[][]) throws IOException {
	
		if (yAxis.length != y.length)
			throw new IllegalArgumentException("outputAreaGraph: row labels don't match the data.");
		for (int i = 0; i < y.length; i++)
			if (xAxis.length != y[i].length)
				throw new IllegalArgumentException("outputAreaGraph: column labels don't match the data.");
		
		File temporary = new File(s + ".tmp");
		try (BufferedWriter b = new BufferedWriter(new FileWriter(temporary))) {
			b.write("MIU_RA \\ MIU_RD");
			for (int i = 0; i < xAxis.length; i++)
				b.write("\t" + label(xAxis[i]));
			b.newLine();
			for (int i = 0; i < yAxis.length; i++) {
				b.write(label(yAxis[i]));
				for (int j = 0; j < y[i].length; j++)
					b.write("\t" + y[i][j]);
				b.newLine();
			}
		}
		Files.move(temporary.toPath(), new File(s).toPath(), StandardCopyOption.REPLACE_EXISTING);
		
	} // outputAreaGraph
	
	// Tidies floating point noise, e.g. 0.15000000000000002 becomes 0.15.
	public static String label(double d) {
		return String.valueOf(Math.round(d * 1e10) / 1e10);
	} // label
	
} // Model
