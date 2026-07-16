import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * ShooterGame3D - Raycasting first-person shooter.
 *
 * Controls:
 *   W / S          - Move forward / backward
 *   A / D          - Strafe left / right
 *   Left / Right   - Rotate
 *   SPACE          - Shoot
 *   R              - Restart (after death)
 */
public class ShooterGame3D extends JFrame {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ShooterGame3D());
    }
    public ShooterGame3D() {
        setTitle("3D Shooter - Raycasting Engine");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        GameWorld world = new GameWorld();
        add(world);
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
        world.requestFocusInWindow();
    }
}

// ─────────────────────────── Enemy ───────────────────────────
class Enemy {
    double x, y;
    boolean dead = false;
    int hitFlash = 0;
    Enemy(double x, double y) { this.x = x; this.y = y; }
}

// ─────────────────────────── GameWorld ────────────────────────
class GameWorld extends JPanel implements Runnable {

    // Screen
    static final int W = 800, H = 500;

    // FOV / projection
    static final double FOV     = Math.PI / 3.0;
    static final double HALF_FOV = FOV / 2.0;

    // Map (0 = empty, 1 = wall)
    static final int MAP_W = 20, MAP_H = 20;
    static final int[] MAP = {
        1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,1,1,1,0,0,0,0,0,0,1,1,0,0,0,0,0,1,
        1,0,0,1,0,0,0,0,0,0,0,0,1,0,0,0,0,0,0,1,
        1,0,0,1,0,0,0,1,1,0,0,0,1,0,0,0,0,0,0,1,
        1,0,0,0,0,0,0,1,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,0,0,0,0,1,0,0,0,0,0,0,0,1,1,1,0,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,0,0,0,1,
        1,0,0,0,1,1,1,0,0,0,0,0,0,0,0,1,0,0,0,1,
        1,0,0,0,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,0,1,0,0,0,0,0,1,0,0,0,0,0,0,0,0,1,
        1,0,0,0,0,0,0,0,0,0,1,0,0,1,1,0,0,0,0,1,
        1,0,0,0,0,0,0,0,0,0,1,0,0,1,0,0,0,0,0,1,
        1,0,0,1,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,0,1,0,0,0,1,1,0,0,0,0,0,0,1,0,0,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,0,0,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,
        1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1
    };

    // Player state
    double px = 2.5, py = 2.5, pa = 0;
    int health = 100;
    int ammo   = 30;
    int score  = 0;
    boolean alive = true;

    // Input
    boolean[] keys = new boolean[256];

    // Shooting
    int shootCooldown = 0;
    int gunAnim = 0;
    boolean justShot = false;

    // Enemies
    List<Enemy> enemies = new ArrayList<>();

    // Z-buffer
    double[] zBuf = new double[W];

    // Render buffer
    BufferedImage frame = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);

    // Thread
    Thread thread;
    volatile boolean running = true;

    // ── Constructor ──────────────────────────────────────────
    public GameWorld() {
        setPreferredSize(new Dimension(W, H));
        setFocusable(true);

        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                if (k < 256) keys[k] = true;
                if (k == KeyEvent.VK_SPACE) tryShoot();
                if (k == KeyEvent.VK_R && !alive) restartGame();
            }
            @Override public void keyReleased(KeyEvent e) {
                int k = e.getKeyCode();
                if (k < 256) keys[k] = false;
            }
        });

        resetEnemies();

        thread = new Thread(this);
        thread.setDaemon(true);
        thread.start();
    }

    void resetEnemies() {
        enemies.clear();
        enemies.add(new Enemy(5.5, 5.5));
        enemies.add(new Enemy(10.5, 3.5));
        enemies.add(new Enemy(15.5, 8.5));
        enemies.add(new Enemy( 3.5,14.5));
        enemies.add(new Enemy(12.5,12.5));
        enemies.add(new Enemy( 7.5,17.5));
        enemies.add(new Enemy(17.5,15.5));
    }

    void restartGame() {
        px = 2.5; py = 2.5; pa = 0;
        health = 100; ammo = 30; score = 0; alive = true;
        shootCooldown = 0; gunAnim = 0;
        resetEnemies();
    }

    // ── Game Loop ────────────────────────────────────────────
    @Override
    public void run() {
        while (running) {
            update();
            renderFrame();
            repaint();
            try { Thread.sleep(16); } catch (InterruptedException ignored) {}
        }
    }

    void update() {
        if (!alive) return;
        if (shootCooldown > 0) shootCooldown--;
        if (gunAnim > 0) gunAnim--;

        double moveSpeed = 0.055;
        double rotSpeed  = 0.040;

        if (keys[KeyEvent.VK_LEFT])  pa -= rotSpeed;
        if (keys[KeyEvent.VK_RIGHT]) pa += rotSpeed;

        double dx = 0, dy = 0;
        if (keys[KeyEvent.VK_W] || keys[KeyEvent.VK_UP])   { dx += Math.cos(pa); dy += Math.sin(pa); }
        if (keys[KeyEvent.VK_S] || keys[KeyEvent.VK_DOWN])  { dx -= Math.cos(pa); dy -= Math.sin(pa); }
        // Strafe
        if (keys[KeyEvent.VK_A]) { dx += Math.cos(pa - Math.PI/2); dy += Math.sin(pa - Math.PI/2); }
        if (keys[KeyEvent.VK_D]) { dx += Math.cos(pa + Math.PI/2); dy += Math.sin(pa + Math.PI/2); }

        double nx = px + dx * moveSpeed;
        double ny = py + dy * moveSpeed;
        if (isOpen(nx, py)) px = nx;
        if (isOpen(px, ny)) py = ny;

        // Update enemies (simple seek AI + hit player)
        for (Enemy e : enemies) {
            if (e.dead) continue;
            if (e.hitFlash > 0) e.hitFlash--;
            double ex = px - e.x, ey = py - e.y;
            double dist = Math.sqrt(ex*ex + ey*ey);
            if (dist > 0 && dist < 10) {
                double spd = 0.012;
                double enx = e.x + (ex/dist)*spd;
                double eny = e.y + (ey/dist)*spd;
                if (isOpen(enx, e.y)) e.x = enx;
                if (isOpen(e.x, eny)) e.y = eny;
            }
            if (dist < 0.75) {
                health = Math.max(0, health - 1);
                if (health == 0) alive = false;
            }
        }
    }

    boolean isOpen(double x, double y) {
        int mx = (int)x, my = (int)y;
        if (mx < 0 || mx >= MAP_W || my < 0 || my >= MAP_H) return false;
        return MAP[my * MAP_W + mx] == 0;
    }

    void tryShoot() {
        if (!alive || ammo <= 0 || shootCooldown > 0) return;
        ammo--;
        shootCooldown = 22;
        gunAnim = 10;
        justShot = true;

        double closestDist = Double.MAX_VALUE;
        Enemy closestEnemy = null;
        for (Enemy e : enemies) {
            if (e.dead) continue;
            double ex = e.x - px, ey = e.y - py;
            double dist = Math.sqrt(ex*ex + ey*ey);
            double angleToEnemy = Math.atan2(ey, ex);
            double diff = normalizeAngle(angleToEnemy - pa);
            if (Math.abs(diff) < 0.18 && dist < 20 && dist < closestDist) {
                closestDist = dist; closestEnemy = e;
            }
        }
        if (closestEnemy != null) {
            closestEnemy.dead = true;
            score += 100 + (int)(500 / closestDist);
        }
    }

    double normalizeAngle(double a) {
        while (a >  Math.PI) a -= 2*Math.PI;
        while (a < -Math.PI) a += 2*Math.PI;
        return a;
    }

    // ── Renderer ─────────────────────────────────────────────
    void renderFrame() {
        int[] pix = new int[W * H];

        // Sky
        for (int y = 0; y < H/2; y++) {
            float t = (float)y / (H/2);
            pix[y*W] = 0; // initialise first col
            int r = (int)(8  + t*12), g = (int)(10 + t*18), b = (int)(35 + t*40);
            int col = (r<<16)|(g<<8)|b;
            for (int x = 0; x < W; x++) pix[y*W+x] = col;
        }
        // Floor
        for (int y = H/2; y < H; y++) {
            float t = (float)(y - H/2) / (H/2);
            int r = (int)(25+t*15), g = (int)(22+t*12), b = (int)(18+t*10);
            int col = (r<<16)|(g<<8)|b;
            for (int x = 0; x < W; x++) pix[y*W+x] = col;
        }

        // Raycasting
        double camDirX = Math.cos(pa), camDirY = Math.sin(pa);
        double camPlX  = -Math.sin(pa) * 0.66;
        double camPlY  =  Math.cos(pa) * 0.66;

        for (int x = 0; x < W; x++) {
            double cameraX = 2.0 * x / W - 1.0;
            double rayDX   = camDirX + camPlX * cameraX;
            double rayDY   = camDirY + camPlY * cameraX;

            int mapX = (int)px, mapY = (int)py;
            double ddX = (rayDX == 0) ? 1e30 : Math.abs(1.0/rayDX);
            double ddY = (rayDY == 0) ? 1e30 : Math.abs(1.0/rayDY);
            double sdX, sdY;
            int stepX, stepY;

            if (rayDX < 0) { stepX = -1; sdX = (px-mapX)*ddX; }
            else           { stepX =  1; sdX = (mapX+1.0-px)*ddX; }
            if (rayDY < 0) { stepY = -1; sdY = (py-mapY)*ddY; }
            else           { stepY =  1; sdY = (mapY+1.0-py)*ddY; }

            boolean hit = false; int side = 0;
            while (!hit) {
                if (sdX < sdY) { sdX += ddX; mapX += stepX; side = 0; }
                else           { sdY += ddY; mapY += stepY; side = 1; }
                if (mapX < 0||mapX>=MAP_W||mapY < 0||mapY>=MAP_H) break;
                if (MAP[mapY*MAP_W+mapX] != 0) hit = true;
            }

            double perpDist = (side==0) ? sdX-ddX : sdY-ddY;
            if (perpDist <= 0) perpDist = 0.001;
            zBuf[x] = perpDist;

            int lineH  = (int)(H / perpDist);
            int drawS  = Math.max(0, H/2 - lineH/2);
            int drawE  = Math.min(H-1, H/2 + lineH/2);

            float bright = (float)Math.min(1.0, 1.8/perpDist);
            if (side == 1) bright *= 0.55f;

            // Brick-like color variation by map tile
            int tileColor = (mapX + mapY) % 3;
            int wr, wg, wb;
            if (tileColor == 0) { wr=(int)(190*bright); wg=(int)(140*bright); wb=(int)(100*bright); }
            else if (tileColor==1){ wr=(int)(170*bright); wg=(int)(120*bright); wb=(int)(90*bright); }
            else                 { wr=(int)(200*bright); wg=(int)(150*bright); wb=(int)(110*bright); }

            int wallCol = (wr<<16)|(wg<<8)|wb;
            for (int y = drawS; y <= drawE; y++) pix[y*W+x] = wallCol;
        }

        // Sprites (enemies)
        enemies.sort((a, b) -> {
            double da = dist2(px,py,a.x,a.y), db = dist2(px,py,b.x,b.y);
            return Double.compare(db, da);
        });

        for (Enemy e : enemies) {
            if (e.dead) continue;
            double sx = e.x - px, sy = e.y - py;
            double invDet = 1.0/(camPlX*camDirY - camDirX*camPlY);
            double tx = invDet*(camDirY*sx - camDirX*sy);
            double ty = invDet*(-camPlY*sx + camPlX*sy);
            if (ty <= 0) continue;

            int ssX    = (int)((W/2)*(1 + tx/ty));
            int sprH   = Math.abs((int)(H/ty));
            int sprW   = sprH;
            int startY = Math.max(0, H/2 - sprH/2);
            int endY   = Math.min(H-1, H/2 + sprH/2);
            int startX = Math.max(0, ssX - sprW/2);
            int endX   = Math.min(W-1, ssX + sprW/2);

            float br   = (float)Math.min(1.0, 2.0/ty);

            for (int sx2 = startX; sx2 <= endX; sx2++) {
                if (ty >= zBuf[sx2]) continue;
                int texX = (int)((sx2-(ssX-sprW/2))*64.0/Math.max(sprW,1));
                for (int sy2 = startY; sy2 <= endY; sy2++) {
                    int texY = (int)((sy2-(H/2-sprH/2))*64.0/Math.max(sprH,1));
                    int col  = enemyPixel(texX, texY, e.hitFlash);
                    if (col == -1) continue;
                    int r=(int)(((col>>16)&0xff)*br);
                    int g=(int)(((col>>8)&0xff)*br);
                    int b=(int)((col&0xff)*br);
                    pix[sy2*W+sx2] = (r<<16)|(g<<8)|b;
                }
            }
        }

        // Blit pixel array into buffer image
        frame.setRGB(0,0,W,H,pix,0,W);

        // Draw overlays with Graphics2D
        Graphics2D g2 = frame.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        drawGun(g2);
        drawCrosshair(g2);
        drawHUD(g2);
        if (!alive) drawDeathScreen(g2);
        g2.dispose();
    }

    double dist2(double ax,double ay,double bx,double by) {
        double dx=ax-bx,dy=ay-by; return dx*dx+dy*dy;
    }

    // Procedural enemy sprite (64x64 texel space)
    int enemyPixel(int tx, int ty, int flash) {
        if (tx<0||tx>63||ty<0||ty>63) return -1;
        // Silhouette mask (roughly humanoid)
        boolean inHead = tx>14&&tx<50&&ty>4&&ty<34;
        boolean inBody = tx>10&&tx<53&&ty>33&&ty<58;
        boolean inArms = (tx>2&&tx<14&&ty>35&&ty<54)||(tx>50&&tx<61&&ty>35&&ty<54);
        boolean inLegs = (tx>14&&tx<28&&ty>57&&ty<64)||(tx>34&&tx<50&&ty>57&&ty<64);
        if (!inHead&&!inBody&&!inArms&&!inLegs) return -1;

        if (flash > 0) return 0xFF5555;

        if (inHead) {
            // Eyes
            if ((tx>19&&tx<26&&ty>15&&ty<22)||(tx>37&&tx<44&&ty>15&&ty<22)) return 0xFF3300;
            // Teeth / mouth
            if (ty>26&&ty<32&&tx>22&&tx<42) return (tx%4<2)?0xFFFFFF:0x880000;
            return 0xB06820; // face skin
        }
        if (inBody)  return (ty%8<4)?0x22520A:0x1C4408; // camo green
        if (inArms)  return 0x22520A;
        if (inLegs)  return 0x2A2A2A;
        return -1;
    }

    void drawGun(Graphics2D g2) {
        int bounce = (gunAnim > 5) ? (10-gunAnim)*5 : gunAnim*5;
        int gx = W/2 - 35, gy = H - 220 + bounce;

        // Shadow under gun
        g2.setColor(new Color(0,0,0,60));
        g2.fillOval(gx-10, H-40, 90, 20);

        // Barrel
        g2.setColor(new Color(55,55,55));
        g2.fillRoundRect(gx+25, gy+10, 18, 130, 4, 4);
        g2.setColor(new Color(85,85,85));
        g2.fillRoundRect(gx+28, gy+12, 8, 90, 3, 3);

        // Body
        g2.setColor(new Color(70,70,70));
        g2.fillRoundRect(gx, gy+80, 70, 110, 12, 12);
        g2.setColor(new Color(100,100,100));
        g2.fillRoundRect(gx+5, gy+85, 20, 60, 5, 5);

        // Grip
        g2.setColor(new Color(50,35,20));
        g2.fillRoundRect(gx+20, gy+150, 28, 40, 8, 8);

        // Muzzle flash
        if (shootCooldown > 15) {
            int fs = (shootCooldown-15)*7;
            g2.setColor(new Color(255,200,50,220));
            g2.fillOval(gx+25, gy-fs/2, fs, fs);
            g2.setColor(new Color(255,255,200,140));
            g2.fillOval(gx+31, gy-fs/3, fs/3, fs/3);
            // Muzzle light on scene
            g2.setColor(new Color(255,200,80,(shootCooldown-15)*12));
            g2.fillRect(0, H/2-80, W, 160);
        }
    }

    void drawCrosshair(Graphics2D g2) {
        int cx = W/2, cy = H/2;
        g2.setStroke(new BasicStroke(1.8f));
        g2.setColor(new Color(0,0,0,130));
        for (int d : new int[]{-1,0,1}) {
            g2.drawLine(cx+d-18,cy,cx+d-6,cy); g2.drawLine(cx+d+6,cy,cx+d+18,cy);
            g2.drawLine(cx,cy+d-18,cx,cy+d-6); g2.drawLine(cx,cy+d+6,cx,cy+d+18);
        }
        g2.setColor(new Color(255,255,255,220));
        g2.drawLine(cx-18,cy,cx-6,cy); g2.drawLine(cx+6,cy,cx+18,cy);
        g2.drawLine(cx,cy-18,cx,cy-6); g2.drawLine(cx,cy+6,cx,cy+18);
        g2.fillOval(cx-3,cy-3,6,6);
    }

    void drawHUD(Graphics2D g2) {
        // Bottom bar background
        g2.setColor(new Color(0,0,0,170));
        g2.fillRect(0, H-65, W, 65);
        g2.setColor(new Color(80,220,100,60));
        g2.fillRect(0, H-66, W, 2);

        Font labelFont = new Font("Monospaced", Font.BOLD, 12);
        Font valueFont = new Font("Monospaced", Font.BOLD, 26);

        // ─ Health
        g2.setFont(labelFont);
        g2.setColor(new Color(255,100,100));
        g2.drawString("HEALTH", 20, H-46);
        drawBar(g2, 20, H-38, 170, 14, health/100.0, new Color(220,50,50), new Color(70,15,15));
        g2.setFont(new Font("Monospaced", Font.BOLD, 14));
        g2.setColor(Color.WHITE);
        g2.drawString(health+"%", 200, H-26);

        // ─ Ammo (centre)
        g2.setFont(labelFont);
        g2.setColor(new Color(255,200,50));
        g2.drawString("AMMO", W/2-30, H-46);
        g2.setFont(valueFont);
        g2.setColor(ammo > 5 ? Color.WHITE : new Color(255,80,80));
        g2.drawString(String.valueOf(ammo), W/2-20, H-14);

        // ─ Score (right)
        g2.setFont(labelFont);
        g2.setColor(new Color(100,220,100));
        g2.drawString("SCORE", W-160, H-46);
        g2.setFont(valueFont);
        g2.setColor(Color.WHITE);
        g2.drawString(String.format("%06d", score), W-165, H-14);

        // ─ Minimap (top-right)
        drawMinimap(g2);

        // ─ Enemies left indicator
        long alive2 = enemies.stream().filter(e->!e.dead).count();
        g2.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2.setColor(new Color(255,100,80,200));
        g2.drawString("ENEMIES: " + alive2, W/2-50, 20);

        // ─ Controls hint
        g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g2.setColor(new Color(255,255,255,100));
        g2.drawString("W/S:Move  A/D:Strafe  Arrows:Turn  SPACE:Shoot", 10, H-68);
    }

    void drawBar(Graphics2D g2, int x,int y,int w,int h, double fill, Color fg, Color bg) {
        g2.setColor(bg); g2.fillRoundRect(x,y,w,h,4,4);
        if (fill>0) { g2.setColor(fg); g2.fillRoundRect(x,y,(int)(w*fill),h,4,4); }
        g2.setColor(new Color(255,255,255,50));
        g2.setStroke(new BasicStroke(1)); g2.drawRoundRect(x,y,w,h,4,4);
    }

    void drawMinimap(Graphics2D g2) {
        int cs = 5;
        int ox = W - MAP_W*cs - 8, oy = 28;
        g2.setColor(new Color(0,0,0,170));
        g2.fillRect(ox-2, oy-2, MAP_W*cs+4, MAP_H*cs+4);
        for (int my=0; my<MAP_H; my++) for (int mx=0; mx<MAP_W; mx++) {
            g2.setColor(MAP[my*MAP_W+mx]==1 ? new Color(140,120,95) : new Color(35,35,35));
            g2.fillRect(ox+mx*cs, oy+my*cs, cs-1, cs-1);
        }
        for (Enemy e : enemies) {
            if (e.dead) continue;
            g2.setColor(new Color(255,60,60));
            g2.fillOval(ox+(int)(e.x*cs)-2, oy+(int)(e.y*cs)-2, 5, 5);
        }
        int ppx = ox+(int)(px*cs), ppy = oy+(int)(py*cs);
        g2.setColor(new Color(80,220,100));
        g2.fillOval(ppx-3, ppy-3, 6, 6);
        g2.setColor(Color.GREEN);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(ppx, ppy, ppx+(int)(Math.cos(pa)*12), ppy+(int)(Math.sin(pa)*12));
    }

    void drawDeathScreen(Graphics2D g2) {
        g2.setColor(new Color(160,0,0,160));
        g2.fillRect(0,0,W,H);
        // Vignette
        g2.setPaint(new RadialGradientPaint(W/2f,H/2f,W/1.5f,new float[]{0f,1f},
            new Color[]{new Color(0,0,0,0),new Color(180,0,0,200)}));
        g2.fillRect(0,0,W,H);

        g2.setFont(new Font("SansSerif", Font.BOLD, 72));
        g2.setColor(new Color(255,40,40));
        drawCentred(g2, "YOU DIED", H/2-40);
        g2.setFont(new Font("SansSerif", Font.BOLD, 22));
        g2.setColor(new Color(255,180,180));
        drawCentred(g2, "Final Score: "+score, H/2+30);
        g2.setFont(new Font("SansSerif", Font.PLAIN, 17));
        g2.setColor(new Color(220,220,220));
        drawCentred(g2, "Press R to restart", H/2+70);
    }

    void drawCentred(Graphics2D g2, String t, int y) {
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(t, (W-fm.stringWidth(t))/2, y);
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.drawImage(frame, 0, 0, null);
    }
}