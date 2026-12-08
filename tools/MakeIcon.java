import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class MakeIcon {
	public static void main(String[] args) throws Exception {
		int size = Integer.parseInt(args[1]);
		BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.scale(size / 16.0, size / 16.0);
		if (args[0].equals("blackbox")) {
			g.setPaint(new Color(0x1f2937));
			g.fill(new Ellipse2D.Double(1, 1, 14, 14));
			g.setPaint(new Color(0xf59e0b));
			g.fill(new Ellipse2D.Double(2, 2, 12, 12));
			g.setPaint(new Color(0x1f2937));
			g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(8, 8, 8, 4.2));
			g.draw(new Line2D.Double(8, 8, 10.8, 9.6));
			g.dispose();
			ImageIO.write(image, "png", new File(args[2]));
			return;
		}
		boolean stop = args[0].equals("stop");
		g.setPaint(new Color(stop ? 0x7f1d1d : 0x14532d));
		g.fill(new Ellipse2D.Double(1, 1, 14, 14));
		g.setPaint(new Color(stop ? 0xef4444 : 0x22c55e));
		g.fill(new Ellipse2D.Double(2, 2, 12, 12));
		g.setPaint(Color.WHITE);
		if (stop) {
			g.fill(new RoundRectangle2D.Double(5, 5, 6, 6, 1.2, 1.2));
		} else {
			Path2D triangle = new Path2D.Double();
			triangle.moveTo(6.3, 4.6);
			triangle.lineTo(11.6, 8);
			triangle.lineTo(6.3, 11.4);
			triangle.closePath();
			g.fill(triangle);
		}
		g.dispose();
		ImageIO.write(image, "png", new File(args[2]));
	}
}
