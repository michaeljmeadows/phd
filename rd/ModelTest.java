/**
*	ModelTest.java
*
*	Checks for the Agent and Model classes. Needs no libraries: run main.
*/

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public class ModelTest {

	private static int checks = 0;

	public static void main (String [] args) throws Exception {
		testAgreement();
		testDisagreement();
		testNoUpdate();
		testHistoriesStayInStep();
		testClustering();
		testExtremists();
		testSettings();
		testSeed();
		testPlotColours();
		testSaving();
		System.out.println("All " + checks + " checks passed.");
	}

	private static void check (boolean ok, String what) {
		checks++;
		if (!ok)
			throw new AssertionError("FAILED: " + what);
	}

	private static void checkClose (double actual, double expected, String what) {
		check(Math.abs(actual - expected) < 1e-9, what + ": expected " + expected + ", got " + actual);
	}

	private static void checkRefused (String... settings) {
		boolean refused = false;
		try {
			Model.configure(settings);
		} catch (IllegalArgumentException e) {
			refused = true;
		}
		check(refused, "should refuse " + Arrays.toString(settings));
	}

	// Expected values below are worked out by hand from the equations.
	private static void testAgreement () {
		Model.configure(new String [] {});
		Model.MIU_RA = 0.5;
		Agent i = new Agent(0, 0.0, 1.0), j = new Agent(1, 0.5, 0.5);
		// Overlap h = 1.0 - 0.0 = 1.0. RA on i = 1/0.5 - 1 = 1. RA on j = 1/1 - 1 = 0.
		Model.interact(i, j);
		checkClose(i.getOpinion(), 0.25, "agreement moves i's opinion");
		checkClose(i.getUncertainty(), 0.75, "agreement moves i's uncertainty");
		checkClose(j.getOpinion(), 0.5, "j's opinion is unmoved");
		checkClose(j.getUncertainty(), 0.5, "j's uncertainty is unmoved");
	}

	private static void testDisagreement () {
		Model.configure(new String [] { "LAMBDA=1" });
		Model.MIU_RD = 0.1;
		Agent i = new Agent(0, -0.4, 0.2), j = new Agent(1, 0.4, 0.2);
		// Gap g = 0.2 - -0.2 = 0.4. RD = 0.4/0.2 - 1 = 1. Step = 0.1 * 1 * 0.8.
		Model.interact(i, j);
		checkClose(i.getOpinion(), -0.48, "disagreement pushes i away");
		checkClose(j.getOpinion(), 0.48, "disagreement pushes j away");

		Model.configure(new String [] { "LAMBDA=1", "WITH_RD=false" });
		Model.MIU_RD = 0.1;
		i = new Agent(0, -0.4, 0.2);
		j = new Agent(1, 0.4, 0.2);
		Model.interact(i, j);
		checkClose(i.getOpinion(), -0.4, "no disagreement when WITH_RD=false");
	}

	private static void testNoUpdate () {
		Model.configure(new String [] { "LAMBDA=0" });
		Model.MIU_RD = 0.5;
		Agent i = new Agent(0, -0.4, 0.2), j = new Agent(1, 0.4, 0.2);
		Model.interact(i, j);
		checkClose(i.getOpinion(), -0.4, "no disagreement when LAMBDA=0");
		checkClose(j.getUncertainty(), 0.2, "uncertainty kept when LAMBDA=0");
	}

	private static void testHistoriesStayInStep () {
		Model.configure(new String [] { "SEED=1", "PE=0.1", "INTERACTIONS=20000" });
		Model.MIU_RA = 0.05;
		Model.MIU_RD = 0.7;
		for (Agent a : Model.simulate())
			check(a.getNumberOfOpinions() == a.getNumberOfUncertainties(), "histories are the same length");
	}

	private static void testClustering () {
		for (String ke : new String [] { "0", "0.25", "0.5", "0.75", "1" }) {
			for (int m : new int [] { 2, 5, 10 }) {
				Model.configure(new String [] { "SEED=2", "M=" + m, "MIU_KE=" + ke, "INTERACTIONS=0" });
				for (int repeat = 0; repeat < 20; repeat++) {
					int links = 0;
					for (Agent a : Model.simulate()) {
						Set<Integer> ids = new HashSet<Integer>();
						for (int i = 0; i < a.getNumberOfNeighbours(); i++) {
							Agent b = a.getNeighbour(i);
							check(ids.add(b.getID()), "no pair is linked twice");
							check(b != a, "nobody is their own neighbour");
							check(b.hasNeighbour(a), "links go both ways");
						}
						links += ids.size();
					}
					check(links == m * (m - 1) + 2 * m * (Model.N - m), "each new agent makes M links");
				}
			}
		}
	}

	private static void testExtremists () {
		Model.configure(new String [] { "SEED=3", "M=5", "MIU_KE=0.5", "PE=0.1", "INTERACTIONS=0" });
		int runs = 1000, positive = 0, count = 0;
		double ids = 0.0;
		for (int run = 0; run < runs; run++)
			for (Agent a : Model.simulate())
				if (a.wasInitExtreme()) {
					count++;
					ids += a.getID();
					if (a.getOpinion() > 0)
						positive++;
					check(Math.abs(a.getOpinion()) >= Model.E_OP_BOUND, "extremists have extreme opinions");
					checkClose(a.getUncertainty(), Model.E_U, "extremists are certain");
				}
		check(count == runs * 20, "10% of 200 agents are extremists");
		check(positive == runs * 10, "extremists are split evenly");
		// Random picks from 0-199 average 99.5. The first 20 would average 9.5.
		check(Math.abs(ids / count - 99.5) < 3.0, "extremists are spread across the network");

		Model.configure(new String [] { "N=100", "PE=0.29" });
		check(Model.numberOfExtremists() == 29, "rounding doesn't lose an extremist");
	}

	private static void testSettings () {
		Model.configure(new String [] {});
		check(Model.M == Model.N && Model.PE == 0.0 && Model.LAMBDA == 0.4, "defaults");
		check(Model.MIU_RA_VALUES.length == 17 && Model.MIU_RA_VALUES[0] == 0.0, "sweep starts at 0");
		checkClose(Model.MIU_RA_VALUES[16], 0.8, "sweep reaches 0.8");

		Model.configure(new String [] { "NE_U=0.7", "INTERACTIONS=0" });
		for (Agent a : Model.simulate())
			checkClose(a.getUncertainty(), 0.7, "NE_U is used");

		checkRefused("NE_U=0");
		checkRefused("NE_U=NaN");
		checkRefused("M=1");
		checkRefused("M=201");
		checkRefused("PE=1");
		checkRefused("LAMBDA=1.1");
		checkRefused("N=lots");
		checkRefused("LAMDA=0.4");
		checkRefused("nonsense");
		checkRefused("WITH_RD=yes");
		checkRefused("WITH_RD=false", "MIU_RD=0.5");
	}

	private static void testSeed () {
		String [] settings = { "SEED=4", "INTERACTIONS=20000", "PE=0.1", "M=5", "MIU_KE=0.5" };
		double [][] opinions = new double[2][200];
		for (int run = 0; run < 2; run++) {
			Model.configure(settings);
			Model.MIU_RA = 0.05;
			Model.MIU_RD = 0.7;
			List<Agent> agents = Model.simulate();
			for (int i = 0; i < agents.size(); i++)
				opinions[run][i] = agents.get(i).getOpinion();
		}
		check(Arrays.equals(opinions[0], opinions[1]), "the same seed gives the same answer");
	}

	private static void testPlotColours () throws IOException {
		int red = 0xff0000, yellow = 0xffff00, green = 0x00ff00;
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		double [] uncertainties = { 0.05, 0.25, 0.2501, 0.5 };
		int [] colours = { red, yellow, yellow, green };
		for (int i = 0; i < colours.length; i++) {
			Model.updateRGB(image, 0, 0, uncertainties[i]);
			check((image.getRGB(0, 0) & 0xffffff) == colours[i], "colour for uncertainty " + uncertainties[i]);
		}

		// An uncertain agent whose opinion never changes must stay green.
		Model.configure(new String [] { "LAMBDA=0" });
		Agent i = new Agent(0, -0.9, 0.5), j = new Agent(1, 0.9, 0.5);
		for (int n = 0; n < 5; n++)
			Model.interact(i, j);
		Path folder = Files.createTempDirectory("modeltest");
		Path plot = folder.resolve("graph.png");
		try {
			Model.outputDeffuantTrajectories(plot.toString(), Arrays.asList(i, j));
			image = ImageIO.read(plot.toFile());
			for (int x = 0; x < image.getWidth(); x++)
				check((image.getRGB(x, 190) & 0xffffff) == green, "plot colour at step " + x);
		} finally {
			Files.deleteIfExists(plot);
			Files.delete(folder);
		}
	}

	private static void testSaving () throws IOException {
		Path folder = Files.createTempDirectory("modeltest");
		Path file = folder.resolve("y.txt");
		try {
			Model.outputAreaGraph(file.toString(), new double [] { 0.0, 0.05 * 3 }, new double [] { 0.5 }, new double [][] {{ 0.25, Double.NaN }});
			List<String> lines = Files.readAllLines(file);
			check(lines.get(0).equals("MIU_RA \\ MIU_RD\t0.0\t0.15"), "column labels");
			check(lines.get(1).equals("0.5\t0.25\tNaN"), "row label and data");

			boolean failed = false;
			try {
				Model.outputAreaGraph(folder.resolve("missing").resolve("y.txt").toString(), new double [] { 0.0 }, new double [] { 0.0 }, new double [][] {{ 0.0 }});
			} catch (IOException e) {
				failed = true;
			}
			check(failed, "failing to save is reported");
		} finally {
			Files.deleteIfExists(file);
			Files.delete(folder);
		}

		Model.configure(new String [] { "SEED=1" });
		String first = Model.describeSettings();
		for (String other : new String [] { "N=400", "M=5", "PE=0.1", "MIU_KE=0.5", "NE_U=1", "LAMBDA=0.2", "SAMPLES=5", "INTERACTIONS=5", "WITH_RD=false", "MIU_RA=0.5", "MIU_RD=0.5", "SEED=2" }) {
			Model.configure(new String [] { "SEED=1", other });
			check(!Model.describeSettings().equals(first), other + " changes the file name");
		}
	}

} // ModelTest
