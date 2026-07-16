import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.LinkedList;
import java.util.Random;

/**
 * SnakeGame - A classic Snake game built with Java Swing.
 *
 * Controls:
 *   Arrow Keys or WASD - Move the snake
 *   P                  - Pause / Resume
 *   R or Enter         - Restart after Game Over
 */
public class SnakeGame extends JFrame {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new SnakeGame());
    }

    public SnakeGame() {
        setTitle("Snake Game");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        GamePanel panel = new GamePanel();
        add(panel);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }
}

class GamePanel extends JPanel implements ActionListener {

    static final int CELL_SIZE  = 24;
    static final int COLS       = 25;
    static final int ROWS       = 25;
    static final int WIDTH      = COLS * CELL_SIZE;
    static final int HEIGHT     = ROWS * CELL_SIZE;
    static final int BASE_DELAY = 150;

    static final Color BG_TOP        = new Color(10, 15, 30);
    static final Color BG_BOT        = new Color(15, 25, 50);
    static final Color GRID_COLOR    = new Color(30, 45, 70, 80);
    static final Color SNAKE_HEAD    = new Color(80, 220, 100);
    static final Color SNAKE_BODY    = new Color(50, 180, 70);
    static final Color SNAKE_OUTLINE = new Color(30, 120, 50);
    static final Color FOOD_COLOR    = new Color(255, 75, 75);
    static final Color FOOD_SHINE    = new Color(255, 180, 180, 200);
    static final Color SCORE_COLOR   = new Color(200, 230, 255);
    static final Color OVERLAY_BG    = new Color(0, 0, 0, 175);
    static final Color PAUSE_COLOR   = new Color(255, 200, 50);

    enum State { RUNNING, PAUSED, GAME_OVER }

    LinkedList<Point> snake = new LinkedList<>();
    Point food;
    int dx = 1, dy = 0;
    int nextDx = 1, nextDy = 0;
    int score = 0;
    int highScore = 0;
    State state = State.RUNNING;
    Timer timer;
    Random rng = new Random();

    Font fontScore;
    Font fontBig;
    Font fontSub;

    public GamePanel() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);
        fontScore = new Font("SansSerif", Font.BOLD, 16);
        fontBig   = new Font("SansSerif", Font.BOLD, 42);
        fontSub   = new Font("SansSerif", Font.PLAIN, 16);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e.getKeyCode());
            }
        });
        initGame();
    }

    void initGame() {
        snake.clear();
        int startX = COLS / 2;
        int startY = ROWS / 2;
        snake.addFirst(new Point(startX,     startY));
        snake.addFirst(new Point(startX + 1, startY));
        snake.addFirst(new Point(startX + 2, startY));
        dx = 1; dy = 0;
        nextDx = 1; nextDy = 0;
        score = 0;
        state = State.RUNNING;
        spawnFood();
        if (timer != null) timer.stop();
        timer = new Timer(BASE_DELAY, this);
        timer.start();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (state != State.RUNNING) return;
        dx = nextDx;
        dy = nextDy;
        Point head = snake.getFirst();
        Point next = new Point(head.x + dx, head.y + dy);
        if (next.x < 0 || next.x >= COLS || next.y < 0 || next.y >= ROWS) {
            endGame(); return;
        }
        for (int i = 0; i < snake.size() - 1; i++) {
            if (snake.get(i).equals(next)) { endGame(); return; }
        }
        snake.addFirst(next);
        if (next.equals(food)) {
            score++;
            if (score > highScore) highScore = score;
            spawnFood();
            adjustSpeed();
        } else {
            snake.removeLast();
        }
        repaint();
    }

    void endGame() {
        state = State.GAME_OVER;
        timer.stop();
        repaint();
    }

    void adjustSpeed() {
        int delay = Math.max(60, BASE_DELAY - (score / 5) * 10);
        timer.setDelay(delay);
    }

    void spawnFood() {
        Point candidate;
        do { candidate = new Point(rng.nextInt(COLS), rng.nextInt(ROWS)); }
        while (snake.contains(candidate));
        food = candidate;
    }

    void handleKey(int key) {
        if (state == State.RUNNING) {
            if      (key == KeyEvent.VK_UP    || key == KeyEvent.VK_W) { if (dy != 1)  { nextDx = 0;  nextDy = -1; } }
            else if (key == KeyEvent.VK_DOWN  || key == KeyEvent.VK_S) { if (dy != -1) { nextDx = 0;  nextDy = 1;  } }
            else if (key == KeyEvent.VK_LEFT  || key == KeyEvent.VK_A) { if (dx != 1)  { nextDx = -1; nextDy = 0;  } }
            else if (key == KeyEvent.VK_RIGHT || key == KeyEvent.VK_D) { if (dx != -1) { nextDx = 1;  nextDy = 0;  } }
            else if (key == KeyEvent.VK_P) { state = State.PAUSED; timer.stop(); repaint(); }
        } else if (state == State.PAUSED) {
            if (key == KeyEvent.VK_P) { state = State.RUNNING; timer.start(); repaint(); }
        } else if (state == State.GAME_OVER) {
            if (key == KeyEvent.VK_R || key == KeyEvent.VK_ENTER) initGame();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        drawBackground(g2);
        drawGrid(g2);
        drawFood(g2);
        drawSnake(g2);
        drawHUD(g2);
        if (state == State.PAUSED)    drawPauseOverlay(g2);
        if (state == State.GAME_OVER) drawGameOverOverlay(g2);
    }

    void drawBackground(Graphics2D g2) {
        GradientPaint gp = new GradientPaint(0, 0, BG_TOP, 0, HEIGHT, BG_BOT);
        g2.setPaint(gp);
        g2.fillRect(0, 0, WIDTH, HEIGHT);
    }

    void drawGrid(Graphics2D g2) {
        g2.setColor(GRID_COLOR);
        g2.setStroke(new BasicStroke(0.5f));
        for (int x = 0; x <= WIDTH;  x += CELL_SIZE) g2.drawLine(x, 0, x, HEIGHT);
        for (int y = 0; y <= HEIGHT; y += CELL_SIZE) g2.drawLine(0, y, WIDTH, y);
    }

    void drawFood(Graphics2D g2) {
        if (food == null) return;
        int px = food.x * CELL_SIZE + 2;
        int py = food.y * CELL_SIZE + 2;
        int sz = CELL_SIZE - 4;
        g2.setColor(new Color(255, 75, 75, 50));
        g2.fillOval(px - 3, py - 3, sz + 6, sz + 6);
        g2.setColor(FOOD_COLOR);
        g2.fillOval(px, py, sz, sz);
        g2.setColor(FOOD_SHINE);
        g2.fillOval(px + 3, py + 3, sz / 3, sz / 3);
    }

    void drawSnake(Graphics2D g2) {
        int n = snake.size();
        for (int i = n - 1; i >= 0; i--) {
            Point p = snake.get(i);
            int px = p.x * CELL_SIZE + 2;
            int py = p.y * CELL_SIZE + 2;
            int sz = CELL_SIZE - 4;
            boolean isHead = (i == 0);
            Color fill = isHead ? SNAKE_HEAD : lerpColor(SNAKE_BODY, SNAKE_HEAD, 0.3f * i / n);
            g2.setColor(SNAKE_OUTLINE);
            g2.fillRoundRect(px - 1, py - 1, sz + 2, sz + 2, 8, 8);
            g2.setColor(fill);
            g2.fillRoundRect(px, py, sz, sz, 7, 7);
            if (isHead) drawEyes(g2, p);
        }
    }

    void drawEyes(Graphics2D g2, Point head) {
        int px = head.x * CELL_SIZE;
        int py = head.y * CELL_SIZE;
        int eyeSize = 5;
        int ex1, ey1, ex2, ey2;
        if      (dx ==  1) { ex1 = px + 16; ey1 = py + 5;  ex2 = px + 16; ey2 = py + 14; }
        else if (dx == -1) { ex1 = px + 4;  ey1 = py + 5;  ex2 = px + 4;  ey2 = py + 14; }
        else if (dy == -1) { ex1 = px + 5;  ey1 = py + 4;  ex2 = px + 14; ey2 = py + 4;  }
        else               { ex1 = px + 5;  ey1 = py + 16; ex2 = px + 14; ey2 = py + 16; }
        g2.setColor(Color.WHITE);
        g2.fillOval(ex1, ey1, eyeSize, eyeSize);
        g2.fillOval(ex2, ey2, eyeSize, eyeSize);
        g2.setColor(Color.BLACK);
        g2.fillOval(ex1 + 1, ey1 + 1, 3, 3);
        g2.fillOval(ex2 + 1, ey2 + 1, 3, 3);
    }

    void drawHUD(Graphics2D g2) {
        g2.setColor(new Color(0, 0, 0, 100));
        g2.fillRect(0, 0, WIDTH, 30);
        g2.setFont(fontScore);
        g2.setColor(SCORE_COLOR);
        g2.drawString("Score: " + score, 10, 20);
        String hs = "Best: " + highScore;
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(hs, WIDTH - fm.stringWidth(hs) - 10, 20);
        int level = score / 5 + 1;
        g2.setColor(PAUSE_COLOR);
        g2.drawString("Lvl " + level, WIDTH / 2 - 22, 20);
    }

    void drawPauseOverlay(Graphics2D g2) {
        g2.setColor(OVERLAY_BG);
        g2.fillRect(0, 0, WIDTH, HEIGHT);
        g2.setFont(fontBig);
        g2.setColor(PAUSE_COLOR);
        drawCenteredString(g2, "PAUSED", HEIGHT / 2 - 20);
        g2.setFont(fontSub);
        g2.setColor(Color.LIGHT_GRAY);
        drawCenteredString(g2, "Press P to resume", HEIGHT / 2 + 30);
    }

    void drawGameOverOverlay(Graphics2D g2) {
        g2.setColor(OVERLAY_BG);
        g2.fillRect(0, 0, WIDTH, HEIGHT);
        g2.setFont(fontBig);
        g2.setColor(FOOD_COLOR);
        drawCenteredString(g2, "GAME OVER", HEIGHT / 2 - 50);
        g2.setFont(new Font("SansSerif", Font.BOLD, 22));
        g2.setColor(SCORE_COLOR);
        drawCenteredString(g2, "Score: " + score + "   Best: " + highScore, HEIGHT / 2 + 5);
        g2.setFont(fontSub);
        g2.setColor(Color.LIGHT_GRAY);
        drawCenteredString(g2, "Press R or Enter to restart", HEIGHT / 2 + 45);
    }

    void drawCenteredString(Graphics2D g2, String text, int y) {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, (WIDTH - fm.stringWidth(text)) / 2, y);
    }

    Color lerpColor(Color a, Color b, float t) {
        t = Math.min(1, Math.max(0, t));
        int r  = (int)(a.getRed()   + t * (b.getRed()   - a.getRed()));
        int gv = (int)(a.getGreen() + t * (b.getGreen() - a.getGreen()));
        int bv = (int)(a.getBlue()  + t * (b.getBlue()  - a.getBlue()));
        return new Color(r, gv, bv);
    }
}