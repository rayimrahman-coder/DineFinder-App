import 'dart:async';
import 'dart:convert';
import 'dart:js_interop';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:web/web.dart' as web;

import 'config.dart';

@JS('dinefinder.request')
external JSPromise<JSString> request(
  JSString url,
  JSString payload,
  JSString key,
);
@JS('dinefinder.locate')
external JSPromise<JSString> locate();
@JS('dinefinder.watch')
external int watch(JSFunction update, JSFunction error);
@JS('dinefinder.unwatch')
external void unwatch(int id);
@JS('dinefinder.startCamera')
external JSPromise<JSBoolean> startCamera(
  web.HTMLVideoElement video,
  bool compass,
);
@JS('dinefinder.stopCamera')
external void stopCamera();
@JS('dinefinder.heading')
external double compassHeading();
@JS('dinefinder.speak')
external void speak(String instruction);
@JS('dinefinder.silence')
external void silence();

const green = Color(0xFF143B2B);
const mint = Color(0xFFDDF0E5);
const paper = Color(0xFFF7F5EC);
const muted = Color(0xFF485D51);
typedef Json = Map<String, dynamic>;

void main() => runApp(
  MaterialApp(
    title: 'DineFinder',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(
      colorScheme: ColorScheme.fromSeed(seedColor: green, surface: paper),
      scaffoldBackgroundColor: paper,
    ),
    home: const DiscoveryPage(),
  ),
);

class Point {
  const Point(this.lat, this.lon);

  factory Point.fromJson(Json json) => Point(
    (json['latitude'] as num).toDouble(),
    (json['longitude'] as num).toDouble(),
  );

  factory Point.fromRoute(List<dynamic> pair) =>
      Point((pair[1] as num).toDouble(), (pair[0] as num).toDouble());

  final double lat;
  final double lon;
  Json get json => {'latitude': lat, 'longitude': lon};

  double distanceTo(Point other) {
    const rad = math.pi / 180;
    final dLat = math.sin((other.lat - lat) * rad / 2);
    final dLon = math.sin((other.lon - lon) * rad / 2);
    final h =
        dLat * dLat +
        math.cos(lat * rad) * math.cos(other.lat * rad) * dLon * dLon;
    return 12742017.6 * math.asin(math.sqrt(h.clamp(0, 1)));
  }

  double bearingTo(Point other) {
    const rad = math.pi / 180;
    final delta = (other.lon - lon) * rad;
    final a = lat * rad;
    final b = other.lat * rad;
    return math.atan2(
      math.sin(delta) * math.cos(b),
      math.cos(a) * math.sin(b) - math.sin(a) * math.cos(b) * math.cos(delta),
    );
  }
}

const demoPoint = Point(5.278673, 115.173800);

String metres(num value) => value < 1000
    ? '${value.round()} m'
    : '${(value / 1000).toStringAsFixed(1)} km';

String? safeImage(Object? value) {
  if (value is! String) return null;
  final url = Uri.tryParse(value);
  return url?.scheme == 'https' && url!.host.isNotEmpty && url.userInfo.isEmpty
      ? value
      : null;
}

String? communityImage(Object? path) {
  if (path is! String ||
      !RegExp(
        r'^[0-9a-f-]{36}/(profile|menu)/[0-9a-f-]{36}[.]jpg$',
      ).hasMatch(path))
    return null;
  return '$supabaseUrl/storage/v1/object/public/restaurant-community-media/$path';
}

Future<dynamic> fetchJson(String url, [Json? body]) async => jsonDecode(
  (await request(
    url.toJS,
    (body == null ? '' : jsonEncode(body)).toJS,
    supabasePublicKey.toJS,
  ).toDart).toDart,
);

Future<dynamic> rpc(String name, Json body) =>
    fetchJson('$supabaseUrl/rest/v1/rpc/$name', body);

Widget networkImage(String url, {required BoxFit fit, String? label}) =>
    Image.network(
      url,
      width: double.infinity,
      fit: fit,
      semanticLabel: label,
      webHtmlElementStrategy: WebHtmlElementStrategy.fallback,
      errorBuilder: (_, _, _) => const Center(child: Text('Image unavailable')),
    );

web.HTMLVideoElement cameraVideo() => web.HTMLVideoElement()
  ..autoplay = true
  ..muted = true
  ..playsInline = true
  ..style.width = '100%'
  ..style.height = '100%'
  ..style.objectFit = 'cover';

class CameraView extends StatelessWidget {
  const CameraView(this.video, {super.key});
  final web.HTMLVideoElement video;

  @override
  Widget build(BuildContext context) => HtmlElementView.fromTagName(
    tagName: 'div',
    onElementCreated: (element) =>
        (element as web.HTMLDivElement).append(video),
  );
}

const cameraError =
    'Camera unavailable. Allow camera access in your browser’s site settings, then try again. The restaurant list still works.';

class DiscoveryPage extends StatefulWidget {
  const DiscoveryPage({super.key});

  @override
  State<DiscoveryPage> createState() => _DiscoveryPageState();
}

class _DiscoveryPageState extends State<DiscoveryPage> {
  List<Json>? restaurants;
  Point? position;
  String? status;
  bool busy = false;
  bool demo = false;

  late final web.HTMLVideoElement video = cameraVideo();
  bool cameraActive = false;
  bool cameraPending = false;
  String? cameraWarning;
  int cameraAttempt = 0;

  Future<void> openScanCamera() async {
    if (cameraActive || cameraPending) return;
    final attempt = ++cameraAttempt;
    setState(() {
      cameraPending = true;
      cameraWarning = null;
    });
    try {
      final enabled = (await startCamera(video, false).toDart).toDart;
      if (mounted && attempt == cameraAttempt)
        setState(() => cameraActive = enabled);
    } catch (_) {
      if (mounted && attempt == cameraAttempt)
        setState(() => cameraWarning = cameraError);
    } finally {
      if (mounted && attempt == cameraAttempt)
        setState(() => cameraPending = false);
    }
  }

  void closeScanCamera() {
    if (cameraActive || cameraPending) stopCamera();
    ++cameraAttempt;
    cameraActive = false;
    cameraPending = false;
    cameraWarning = null;
  }

  @override
  void dispose() {
    closeScanCamera();
    super.dispose();
  }

  Future<void> scan(bool useDemo) async {
    if (busy) return;
    if (useDemo) {
      closeScanCamera();
    } else {
      unawaited(openScanCamera());
    }
    setState(() {
      busy = true;
      status = useDemo
          ? 'Loading restaurants near UMSKAL…'
          : 'Waiting for your location…';
    });
    Point center;
    try {
      center = useDemo
          ? demoPoint
          : Point.fromJson(jsonDecode((await locate().toDart).toDart) as Json);
    } catch (_) {
      if (mounted)
        setState(() {
          closeScanCamera();
          busy = false;
          status =
              'Location is unavailable. Allow it in your browser or try the demo.';
        });
      return;
    }
    try {
      if (!mounted) return;
      setState(() => status = 'Searching within 1 km…');
      final rows =
          await rpc('apify_nearby_restaurants', {
                ...center.json,
                'radius_meters': 1000,
              })
              as List;
      if (!mounted) return;
      setState(() {
        position = center;
        demo = useDemo;
        restaurants = rows.cast<Json>();
        status = null;
        busy = false;
      });
    } catch (_) {
      if (mounted)
        setState(() {
          if (restaurants == null) closeScanCamera();
          busy = false;
          status = 'Restaurant search failed. Please try again.';
        });
    }
  }

  bool profile = false;
  String name = browserPreference('dinefinder.name') ?? 'User';

  Future<void> editName() async {
    var value = name;
    final edited = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Settings'),
        content: TextFormField(
          initialValue: name,
          maxLength: 32,
          decoration: const InputDecoration(labelText: 'Display name'),
          onChanged: (text) => value = text,
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, value.trim()),
            child: const Text('Save'),
          ),
        ],
      ),
    );
    if (!mounted || edited == null || edited.isEmpty) return;
    saveBrowserPreference('dinefinder.name', edited);
    setState(() => name = edited);
  }

  @override
  Widget build(BuildContext context) {
    final results = restaurants;
    if (results != null && !profile) {
      return Scaffold(
        appBar: AppBar(
          leading: BackButton(
            onPressed: () => setState(() {
              closeScanCamera();
              restaurants = null;
              status = null;
            }),
          ),
          title: const Text('Discover nearby'),
        ),
        body: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 640),
            child: ListView(
              padding: const EdgeInsets.all(20),
              children: [
                Text(
                  demo ? 'Restaurants near UMSKAL' : 'Nearby restaurants',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                Text(
                  demo
                      ? 'Demo location · ${results.length} within 1 km'
                      : '${results.length} within 1 km',
                ),
                if (status != null) Text(status!),
                if (busy) const LinearProgressIndicator(),
                if (!demo) ...[
                  if (cameraActive)
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 12),
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(18),
                        child: SizedBox(height: 240, child: CameraView(video)),
                      ),
                    ),
                  if (cameraWarning != null)
                    Semantics(liveRegion: true, child: Text(cameraWarning!)),
                  Align(
                    alignment: Alignment.centerLeft,
                    child: TextButton(
                      onPressed: cameraPending
                          ? null
                          : cameraActive
                          ? () => setState(closeScanCamera)
                          : openScanCamera,
                      child: Text(
                        cameraPending
                            ? 'Waiting for camera permission…'
                            : cameraActive
                            ? 'Turn camera off'
                            : 'Turn camera on',
                      ),
                    ),
                  ),
                ],
                if (results.isEmpty)
                  const Padding(
                    padding: EdgeInsets.only(top: 16),
                    child: Text('No restaurants found within 1 km.'),
                  ),
                for (final restaurant in results)
                  Card(
                    color: Colors.white,
                    child: ListTile(
                      leading: const CircleAvatar(
                        backgroundColor: mint,
                        foregroundColor: green,
                        child: Icon(Icons.restaurant),
                      ),
                      title: Text(restaurant['name'] as String),
                      subtitle: Text(
                        restaurant['cuisine'] as String? ?? 'Restaurant',
                      ),
                      trailing: Text(
                        metres(restaurant['distance_meters'] as num),
                      ),
                      onTap: () {
                        setState(closeScanCamera);
                        Navigator.of(context).push(
                          MaterialPageRoute<void>(
                            builder: (_) => DetailsPage(
                              restaurant: restaurant,
                              start: position!,
                              demo: demo,
                            ),
                          ),
                        );
                      },
                    ),
                  ),
                Align(
                  alignment: Alignment.centerLeft,
                  child: TextButton(
                    onPressed: busy ? null : () => scan(demo),
                    child: const Text('Scan again'),
                  ),
                ),
              ],
            ),
          ),
        ),
      );
    }
    return Scaffold(
      extendBody: true,
      bottomNavigationBar: SafeArea(
        minimum: const EdgeInsets.all(12),
        child: Align(
          heightFactor: 1,
          child: Material(
            color: Colors.white,
            elevation: 8,
            shape: const StadiumBorder(),
            clipBehavior: Clip.antiAlias,
            child: SizedBox(
              width: 270,
              child: Padding(
                padding: const EdgeInsets.all(4),
                child: Row(
                  children: [
                    Expanded(
                      child: ShellTab(
                        'Home',
                        Icons.home_rounded,
                        !profile,
                        () => setState(() => profile = false),
                      ),
                    ),
                    Expanded(
                      child: ShellTab(
                        'Profile',
                        Icons.person_rounded,
                        profile,
                        () => setState(() => profile = true),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
      body: Stack(
        fit: StackFit.expand,
        children: [
          Opacity(
            opacity: profile ? .34 : .50,
            child: Image.asset(
              'assets/home_restaurant_building.webp',
              fit: BoxFit.cover,
              alignment: Alignment.bottomCenter,
            ),
          ),
          if (profile)
            const DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [
                    Color(0xFFDFEBDF),
                    Color(0xFFF7F5EC),
                    Color(0x00F7F5EC),
                  ],
                  stops: [0, .34, 1],
                ),
              ),
            ),
          SafeArea(
            child: LayoutBuilder(
              builder: (context, viewport) => SingleChildScrollView(
                child: Center(
                  child: ConstrainedBox(
                    constraints: BoxConstraints(
                      maxWidth: 540,
                      minHeight: math.max(0, viewport.maxHeight - 82),
                    ),
                    child: Padding(
                      padding: const EdgeInsets.fromLTRB(22, 28, 22, 24),
                      child: profile
                          ? Column(
                              children: [
                                const ProfileAvatar(size: 112),
                                const SizedBox(height: 12),
                                Text(
                                  name,
                                  style: Theme.of(context)
                                      .textTheme
                                      .headlineMedium
                                      ?.copyWith(fontWeight: FontWeight.bold),
                                ),
                                const Text(
                                  'Guest profile',
                                  style: TextStyle(color: muted),
                                ),
                                const SizedBox(height: 22),
                                Card(
                                  color: Colors.white,
                                  child: Column(
                                    children: [
                                      ListTile(
                                        leading: const Icon(
                                          Icons.settings_outlined,
                                        ),
                                        title: const Text('Settings'),
                                        subtitle: const Text('Display name'),
                                        onTap: editName,
                                      ),
                                      const Divider(
                                        height: 1,
                                        indent: 56,
                                        endIndent: 16,
                                      ),
                                      ListTile(
                                        leading: const Icon(Icons.help_outline),
                                        title: const Text('Help'),
                                        subtitle: const Text(
                                          'Scanning and walking navigation',
                                        ),
                                        onTap: () => showDialog<void>(
                                          context: context,
                                          builder: (context) => AlertDialog(
                                            title: const Text('Help & support'),
                                            content: const Text(
                                              'Allow location to find restaurants within 1 km. Open a restaurant to see its menu and walking directions. Try demo to test the flow without sharing your location.',
                                            ),
                                            actions: [
                                              TextButton(
                                                onPressed: () =>
                                                    Navigator.pop(context),
                                                child: const Text('Close'),
                                              ),
                                            ],
                                          ),
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ],
                            )
                          : Column(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      'Hello, $name',
                                      style: Theme.of(context)
                                          .textTheme
                                          .headlineMedium
                                          ?.copyWith(
                                            fontWeight: FontWeight.bold,
                                          ),
                                    ),
                                    const SizedBox(height: 6),
                                    const Text(
                                      'Find nearby restaurants and follow walking directions.',
                                      style: TextStyle(color: muted),
                                    ),
                                  ],
                                ),
                                Padding(
                                  padding: const EdgeInsets.symmetric(
                                    vertical: 16,
                                  ),
                                  child: RestaurantOrbit(
                                    diameter: math.min(
                                      320,
                                      math.min(
                                        viewport.maxWidth - 44,
                                        math.max(140, viewport.maxHeight * .42),
                                      ),
                                    ),
                                    openProfile: () =>
                                        setState(() => profile = true),
                                  ),
                                ),
                                Column(
                                  crossAxisAlignment:
                                      CrossAxisAlignment.stretch,
                                  children: [
                                    FilledButton(
                                      onPressed: busy
                                          ? null
                                          : () => scan(false),
                                      style: FilledButton.styleFrom(
                                        backgroundColor: const Color(
                                          0xFF090A09,
                                        ),
                                        foregroundColor: Colors.white,
                                        minimumSize: const Size.fromHeight(70),
                                        shape: RoundedRectangleBorder(
                                          borderRadius: BorderRadius.circular(
                                            18,
                                          ),
                                        ),
                                      ),
                                      child: const Column(
                                        mainAxisSize: MainAxisSize.min,
                                        children: [
                                          Icon(
                                            Icons.camera_alt,
                                            color: Color(0xFF20C775),
                                          ),
                                          Text(
                                            'Scan for Restaurant',
                                            style: TextStyle(
                                              fontWeight: FontWeight.bold,
                                            ),
                                          ),
                                        ],
                                      ),
                                    ),
                                    Center(
                                      child: TextButton(
                                        onPressed: busy
                                            ? null
                                            : () => scan(true),
                                        child: const Text('Try demo'),
                                      ),
                                    ),
                                    if (status != null)
                                      Center(
                                        child: Semantics(
                                          liveRegion: true,
                                          child: Text(status!),
                                        ),
                                      ),
                                    if (busy) const LinearProgressIndicator(),
                                  ],
                                ),
                              ],
                            ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

String? browserPreference(String key) {
  try {
    return web.window.localStorage.getItem(key);
  } catch (_) {
    return null;
  }
}

void saveBrowserPreference(String key, String value) {
  try {
    web.window.localStorage.setItem(key, value);
  } catch (_) {}
}

class ShellTab extends StatelessWidget {
  const ShellTab(this.label, this.icon, this.selected, this.onTap, {super.key});
  final String label;
  final IconData icon;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Semantics(
    selected: selected,
    child: TextButton(
      onPressed: onTap,
      style: TextButton.styleFrom(
        backgroundColor: selected ? mint : Colors.transparent,
        foregroundColor: green,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [Icon(icon, size: 22), Text(label)],
      ),
    ),
  );
}

class ProfileAvatar extends StatelessWidget {
  const ProfileAvatar({required this.size, super.key});
  final double size;

  @override
  Widget build(BuildContext context) => CircleAvatar(
    radius: size / 2,
    backgroundColor: mint,
    child: CircleAvatar(
      radius: size / 2 - 5,
      backgroundColor: Colors.white,
      child: ClipOval(
        child: Image.asset(
          'assets/dinefinder_logo.png',
          width: size - 16,
          height: size - 16,
          fit: BoxFit.contain,
        ),
      ),
    ),
  );
}

class RestaurantOrbit extends StatefulWidget {
  const RestaurantOrbit({
    required this.diameter,
    required this.openProfile,
    super.key,
  });
  final double diameter;
  final VoidCallback openProfile;

  @override
  State<RestaurantOrbit> createState() => _RestaurantOrbitState();
}

class _RestaurantOrbitState extends State<RestaurantOrbit>
    with SingleTickerProviderStateMixin {
  late final AnimationController spin = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 32),
  )..repeat();

  @override
  void dispose() {
    spin.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final size = widget.diameter;
    final reduced = MediaQuery.disableAnimationsOf(context);
    final badge = size * .125;
    return Center(
      child: SizedBox.square(
        dimension: size,
        child: Stack(
          alignment: Alignment.center,
          children: [
            for (final radius in [.28, .43])
              Container(
                width: size * radius * 2,
                height: size * radius * 2,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  border: Border.all(color: green.withValues(alpha: .45)),
                ),
              ),
            AnimatedBuilder(
              animation: spin,
              builder: (context, _) => Stack(
                children: [
                  for (var index = 0; index < 4; index++)
                    orbitBadge(index, size, badge, reduced ? 0 : spin.value),
                ],
              ),
            ),
            IconButton(
              tooltip: 'Open profile',
              onPressed: widget.openProfile,
              icon: ProfileAvatar(size: size * .34),
            ),
          ],
        ),
      ),
    );
  }

  Widget orbitBadge(int index, double size, double badge, double turn) {
    const icons = [
      Icons.restaurant,
      Icons.local_pizza,
      Icons.local_cafe,
      Icons.bakery_dining,
    ];
    const colors = [
      mint,
      Color(0xFFEEDFCC),
      Color(0xFFEEE8D4),
      Color(0xFFEAE2EF),
    ];
    final inner = index < 2;
    final radius = size * (inner ? .28 : .43);
    final angle =
        (inner ? turn : -turn + .25) * math.pi * 2 + (index % 2) * math.pi;
    return Positioned(
      left: (size - badge) / 2 + math.cos(angle) * radius,
      top: (size - badge) / 2 + math.sin(angle) * radius,
      child: CircleAvatar(
        radius: badge / 2,
        backgroundColor: colors[index],
        child: Icon(icons[index], size: badge * .54, color: green),
      ),
    );
  }
}

class DetailsPage extends StatefulWidget {
  const DetailsPage({
    super.key,
    required this.restaurant,
    required this.start,
    required this.demo,
  });
  final Json restaurant;
  final Point start;
  final bool demo;

  @override
  State<DetailsPage> createState() => _DetailsPageState();
}

class _DetailsPageState extends State<DetailsPage> {
  Json? details;
  String? mediaError;
  String? routeStatus;
  bool loadingRoute = false;
  String get savedKey => "dinefinder.saved.${widget.restaurant['id']}";
  late bool saved = browserPreference(savedKey) == 'true';

  @override
  void initState() {
    super.initState();
    loadMedia();
  }

  Future<void> loadMedia() async {
    setState(() {
      details = null;
      mediaError = null;
    });
    try {
      final data = await rpc('apify_restaurant_profile_details', {
        'restaurant_id': widget.restaurant['id'],
      });
      if (mounted) setState(() => details = data as Json? ?? {});
    } catch (_) {
      if (mounted)
        setState(() => mediaError = 'Could not load photos or menus.');
    }
  }

  Future<void> navigate() async {
    final destination = Point.fromJson(widget.restaurant);
    setState(() {
      loadingRoute = true;
      routeStatus = null;
    });
    try {
      final route = await WalkingRoute.fetch(widget.start, destination);
      if (!mounted) return;
      await openNavigation(route, destination);
    } catch (_) {
      if (!mounted) return;
      if (widget.demo) {
        await openNavigation(
          WalkingRoute.sample(widget.start, destination),
          destination,
        );
      } else {
        setState(
          () => routeStatus = 'A walking route couldn’t be loaded. Try again.',
        );
      }
    } finally {
      if (mounted) setState(() => loadingRoute = false);
    }
  }

  Future<void> openNavigation(WalkingRoute route, Point destination) =>
      Navigator.of(context).push(
        MaterialPageRoute<void>(
          builder: (_) => NavigationPage(
            name: widget.restaurant['name'] as String,
            start: widget.start,
            destination: destination,
            route: route,
            demo: widget.demo,
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final restaurant = widget.restaurant;
    final photo =
        communityImage(details?['community_photo_path']) ??
        safeImage(details?['photo_url']);
    final menus = {
      ...(details?['menu_image_urls'] as List? ?? const [])
          .map(safeImage)
          .whereType<String>()
          .take(12),
      ...(details?['community_menu_paths'] as List? ?? const [])
          .map(communityImage)
          .whereType<String>()
          .take(12),
    }.toList();
    final hours = restaurant['opening_hours'] as String?;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Restaurant details'),
        actions: [
          IconButton(
            tooltip: saved
                ? 'Remove from saved restaurants'
                : 'Save restaurant',
            onPressed: () {
              setState(() => saved = !saved);
              saveBrowserPreference(savedKey, saved.toString());
            },
            icon: Icon(
              saved ? Icons.favorite : Icons.favorite_border,
              color: green,
            ),
          ),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Center(
          heightFactor: 1,
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: FilledButton.icon(
              onPressed: loadingRoute ? null : navigate,
              icon: const Icon(Icons.directions_walk),
              label: Text(
                loadingRoute
                    ? 'Finding walking route…'
                    : 'Start walking navigation',
              ),
            ),
          ),
        ),
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 760),
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              if (photo != null)
                ClipRRect(
                  borderRadius: BorderRadius.circular(24),
                  child: SizedBox(
                    height: 265,
                    child: networkImage(
                      photo,
                      fit: BoxFit.cover,
                      label: 'Restaurant photo',
                    ),
                  ),
                ),
              const SizedBox(height: 14),
              Text(
                restaurant['name'] as String,
                style: Theme.of(context).textTheme.headlineLarge?.copyWith(
                  fontFamily: 'Georgia',
                  color: green,
                ),
              ),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  Chip(
                    label: Text(
                      restaurant['cuisine'] as String? ?? 'Restaurant',
                    ),
                  ),
                  Chip(
                    label: Text(
                      '${metres(restaurant['distance_meters'] as num)} away',
                    ),
                  ),
                  if ((restaurant['rating'] as num? ?? 0) > 0)
                    Chip(label: Text('${restaurant['rating']} / 5')),
                ],
              ),
              if (routeStatus != null) Text(routeStatus!),
              if (mediaError != null)
                Row(
                  children: [
                    Expanded(child: Text(mediaError!)),
                    TextButton(
                      onPressed: loadMedia,
                      child: const Text('Retry'),
                    ),
                  ],
                )
              else if (details == null)
                const LinearProgressIndicator(),
              if (menus.isNotEmpty) ...[
                const SizedBox(height: 20),
                Text('Menu', style: Theme.of(context).textTheme.headlineSmall),
                const SizedBox(height: 10),
                SizedBox(
                  height: 180,
                  child: ListView.separated(
                    scrollDirection: Axis.horizontal,
                    itemCount: menus.length,
                    separatorBuilder: (_, _) => const SizedBox(width: 12),
                    itemBuilder: (_, index) => SizedBox(
                      width: 150,
                      child: Card(
                        color: mint,
                        clipBehavior: Clip.antiAlias,
                        child: InkWell(
                          onTap: () => showDialog<void>(
                            context: context,
                            builder: (_) =>
                                MenuViewer(images: menus, initial: index),
                          ),
                          child: networkImage(
                            menus[index],
                            fit: BoxFit.contain,
                            label: 'Open menu image ${index + 1}',
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
              if ((restaurant['description'] as String? ?? '')
                  .trim()
                  .isNotEmpty)
                InfoCard('About', restaurant['description'] as String),
              if ((restaurant['address'] as String? ?? '').trim().isNotEmpty)
                InfoCard('Location', restaurant['address'] as String),
              if (hours != null && hours.trim().isNotEmpty)
                InfoCard('Opening hours', hours),
            ],
          ),
        ),
      ),
    );
  }
}

class InfoCard extends StatelessWidget {
  const InfoCard(this.title, this.content, {super.key});
  final String title;
  final String content;

  @override
  Widget build(BuildContext context) => Card(
    color: Colors.white,
    margin: const EdgeInsets.only(top: 14),
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 6),
          Text(content),
        ],
      ),
    ),
  );
}

class MenuViewer extends StatefulWidget {
  const MenuViewer({super.key, required this.images, required this.initial});
  final List<String> images;
  final int initial;

  @override
  State<MenuViewer> createState() => _MenuViewerState();
}

class _MenuViewerState extends State<MenuViewer> {
  late int page = widget.initial;

  @override
  Widget build(BuildContext context) => Dialog.fullscreen(
    backgroundColor: const Color(0xFF101F1B),
    child: SafeArea(
      child: Column(
        children: [
          ListTile(
            title: const Text('Menu', style: TextStyle(color: Colors.white)),
            trailing: IconButton(
              onPressed: () => Navigator.pop(context),
              tooltip: 'Close menu image',
              icon: const Icon(Icons.close, color: Colors.white),
            ),
          ),
          Expanded(
            child: InteractiveViewer(
              key: ValueKey(page),
              minScale: 1,
              maxScale: 4,
              child: Center(
                child: networkImage(
                  widget.images[page],
                  fit: BoxFit.contain,
                  label: 'Menu image',
                ),
              ),
            ),
          ),
          if (widget.images.length > 1)
            Padding(
              padding: const EdgeInsets.all(10),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  IconButton.filled(
                    tooltip: 'Previous menu image',
                    onPressed: page == 0 ? null : () => setState(() => page--),
                    icon: const Icon(Icons.chevron_left),
                  ),
                  const SizedBox(width: 12),
                  IconButton.filled(
                    tooltip: 'Next menu image',
                    onPressed: page == widget.images.length - 1
                        ? null
                        : () => setState(() => page++),
                    icon: const Icon(Icons.chevron_right),
                  ),
                ],
              ),
            ),
        ],
      ),
    ),
  );
}

class WalkingStep {
  const WalkingStep(this.text, this.location);
  final String text;
  final Point location;
}

class WalkingRoute {
  const WalkingRoute(this.points, this.steps, {this.sampleOnly = false});
  final List<Point> points;
  final List<WalkingStep> steps;
  final bool sampleOnly;

  static Future<WalkingRoute> fetch(Point from, Point to) async {
    final response =
        await fetchJson(
              'https://routing.openstreetmap.de/routed-foot/route/v1/foot/'
              '${from.lon},${from.lat};${to.lon},${to.lat}?geometries=geojson&overview=full&steps=true',
            )
            as Json;
    final routes = response['routes'] as List? ?? [];
    if (routes.isEmpty) throw StateError('No route returned');
    final route = routes.first as Json;
    final points = (route['geometry']['coordinates'] as List)
        .map((pair) => Point.fromRoute(pair as List))
        .toList();
    if (points.length < 2) throw StateError('Invalid route geometry');
    final steps = <WalkingStep>[];
    for (final leg in route['legs'] as List) {
      for (final step in leg['steps'] as List) {
        final maneuver = step['maneuver'] as Json;
        final street = step['name'] as String? ?? '';
        final modifier = maneuver['modifier'];
        final text = switch (maneuver['type']) {
          'arrive' => 'Continue to the restaurant entrance',
          'depart' => 'Start walking',
          _ =>
            modifier == null || modifier == 'straight'
                ? 'Continue straight'
                : 'Turn $modifier',
        };
        steps.add(
          WalkingStep(
            street.isEmpty ? text : '$text on $street',
            Point.fromRoute(maneuver['location'] as List),
          ),
        );
      }
    }
    return WalkingRoute(points, steps);
  }

  factory WalkingRoute.sample(Point from, Point to) => WalkingRoute(
    [from, Point(from.lat, to.lon), to],
    [
      WalkingStep('Follow the sample path', Point(from.lat, to.lon)),
      WalkingStep('Continue to the sample destination', to),
    ],
    sampleOnly: true,
  );
}

class NavigationPage extends StatefulWidget {
  const NavigationPage({
    super.key,
    required this.name,
    required this.start,
    required this.destination,
    required this.route,
    required this.demo,
  });
  final String name;
  final Point start;
  final Point destination;
  final WalkingRoute route;
  final bool demo;

  @override
  State<NavigationPage> createState() => _NavigationPageState();
}

class _NavigationPageState extends State<NavigationPage> {
  late Point position = widget.start;
  late final web.HTMLVideoElement video = cameraVideo();
  Timer? headingTimer;
  int? locationWatch;
  bool camera = false;
  bool changingCamera = false;
  bool voice = false;
  String? warning;
  String? lastSpoken;
  int step = 0;
  double heading = -1;

  double get remaining => position.distanceTo(widget.destination);
  bool get arrived => remaining <= 5;
  List<WalkingStep> get steps => widget.route.steps;
  String get instruction => arrived
      ? 'You’ve arrived at ${widget.name}'
      : steps.isEmpty
      ? 'Follow the walking route'
      : steps[step].text;
  Point get nextPoint =>
      steps.isEmpty ? widget.destination : steps[step].location;

  @override
  void initState() {
    super.initState();
    if (!widget.demo) {
      locationWatch = watch(
        ((JSString fix) {
          if (mounted)
            updatePosition(Point.fromJson(jsonDecode(fix.toDart) as Json));
        }).toJS,
        ((JSAny? _) {
          if (mounted)
            setState(() => warning = 'Waiting for a fresh location fix.');
        }).toJS,
      );
    }
  }

  void updatePosition(Point update) {
    setState(() {
      position = update;
      warning = null;
      while (step < steps.length - 1 && position.distanceTo(nextPoint) <= 12) {
        step++;
      }
    });
    speakInstruction();
  }

  void speakInstruction() {
    if (voice && instruction != lastSpoken) {
      lastSpoken = instruction;
      speak(instruction);
    }
  }

  Future<void> toggleCamera() async {
    if (camera) {
      headingTimer?.cancel();
      stopCamera();
      setState(() => camera = false);
      return;
    }
    setState(() {
      changingCamera = true;
      warning = null;
    });
    try {
      final enabled = (await startCamera(video, true).toDart).toDart;
      if (!mounted || !enabled) return;
      setState(() => camera = true);
      headingTimer = Timer.periodic(const Duration(milliseconds: 180), (_) {
        if (mounted) setState(() => heading = compassHeading());
      });
    } catch (_) {
      stopCamera();
      if (mounted)
        setState(
          () => warning =
              'Camera unavailable. Allow access in your browser’s site settings, then try again. Written directions are still available.',
        );
    } finally {
      if (mounted) setState(() => changingCamera = false);
    }
  }

  @override
  void dispose() {
    headingTimer?.cancel();
    if (locationWatch != null) unwatch(locationWatch!);
    stopCamera();
    silence();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Walking navigation')),
    body: Center(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 760),
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            Text(widget.name, style: Theme.of(context).textTheme.headlineSmall),
            if (widget.demo) const Text('Demo walking · simulated location'),
            const SizedBox(height: 16),
            if (camera)
              ClipRRect(
                borderRadius: BorderRadius.circular(18),
                child: SizedBox(
                  height: 285,
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      CameraView(video),
                      Positioned(
                        top: 10,
                        right: 10,
                        child: SizedBox.square(
                          dimension: 92,
                          child: CustomPaint(
                            painter: RouteMap(
                              widget.route.points,
                              position,
                              widget.destination,
                              heading,
                            ),
                          ),
                        ),
                      ),
                      if (heading >= 0 && !arrived)
                        Center(
                          child: Transform.rotate(
                            angle:
                                position.bearingTo(nextPoint) -
                                heading * math.pi / 180,
                            child: const Icon(
                              Icons.navigation,
                              size: 58,
                              color: Color(0xFFC5FFDB),
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            if (!camera)
              Align(
                alignment: Alignment.centerRight,
                child: SizedBox.square(
                  dimension: 120,
                  child: CustomPaint(
                    painter: RouteMap(
                      widget.route.points,
                      position,
                      widget.destination,
                      -1,
                    ),
                  ),
                ),
              ),
            Text(
              arrived ? 'Arrived' : '${metres(remaining)} to the restaurant',
              style: Theme.of(context).textTheme.headlineSmall,
            ),
            Semantics(liveRegion: true, child: Text(instruction)),
            if (warning != null)
              Padding(
                padding: const EdgeInsets.only(top: 8),
                child: Text(warning!),
              ),
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                OutlinedButton(
                  onPressed: changingCamera ? null : toggleCamera,
                  child: Text(camera ? 'Turn camera off' : 'Turn camera on'),
                ),
                OutlinedButton(
                  onPressed: () {
                    setState(() {
                      voice = !voice;
                      lastSpoken = null;
                    });
                    if (voice) {
                      speakInstruction();
                    } else {
                      silence();
                    }
                  },
                  child: Text(voice ? 'Mute voice' : 'Enable voice'),
                ),
                if (widget.demo)
                  FilledButton(
                    onPressed: arrived
                        ? null
                        : () => updatePosition(
                            step < steps.length - 1
                                ? nextPoint
                                : widget.destination,
                          ),
                    child: const Text('Move along demo route'),
                  ),
              ],
            ),
            const SizedBox(height: 18),
            Text(
              'Walking directions',
              style: Theme.of(context).textTheme.titleLarge,
            ),
            ...steps.map(
              (step) => Padding(
                padding: const EdgeInsets.symmetric(vertical: 5),
                child: Text(step.text),
              ),
            ),
            Text(
              widget.route.sampleOnly
                  ? 'Sample path for testing only.'
                  : 'Routing by FOSSGIS and OpenStreetMap contributors.',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    ),
  );
}

class RouteMap extends CustomPainter {
  RouteMap(this.route, this.position, this.destination, this.heading);
  final List<Point> route;
  final Point position;
  final Point destination;
  final double heading;

  @override
  void paint(Canvas canvas, Size size) {
    final points = [...route, position, destination];
    final latitudes = points.map((point) => point.lat);
    final longitudes = points.map((point) => point.lon);
    final minLat = latitudes.reduce(math.min),
        maxLat = latitudes.reduce(math.max);
    final minLon = longitudes.reduce(math.min),
        maxLon = longitudes.reduce(math.max);
    final centerLat = (minLat + maxLat) / 2, centerLon = (minLon + maxLon) / 2;
    final correction = math.cos(centerLat * math.pi / 180);
    final span = math.max(
      0.0001,
      math.sqrt(
        math.pow(maxLat - minLat, 2) +
            math.pow((maxLon - minLon) * correction, 2),
      ),
    );
    final radius = size.shortestSide / 2;
    final center = size.center(Offset.zero);
    final angle = math.max(0, heading) * math.pi / 180;
    Offset rotate(Offset point) => Offset(
      point.dx * math.cos(angle) + point.dy * math.sin(angle),
      -point.dx * math.sin(angle) + point.dy * math.cos(angle),
    );
    Offset project(Point point) =>
        center +
        rotate(
          Offset(
            (point.lon - centerLon) * correction / span * radius * 1.5,
            (centerLat - point.lat) / span * radius * 1.5,
          ),
        );
    canvas.drawCircle(center, radius - 1, Paint()..color = mint);
    final line = Path()
      ..moveTo(project(route.first).dx, project(route.first).dy);
    for (final point in route.skip(1)) {
      final offset = project(point);
      line.lineTo(offset.dx, offset.dy);
    }
    canvas.drawPath(
      line,
      Paint()
        ..color = green
        ..strokeWidth = 4
        ..style = PaintingStyle.stroke
        ..strokeCap = StrokeCap.round,
    );
    canvas.drawCircle(
      project(destination),
      6,
      Paint()..color = const Color(0xFFAA4335),
    );
    canvas.drawCircle(
      project(position),
      6,
      Paint()..color = const Color(0xFF1967C8),
    );
    final north = TextPainter(
      text: const TextSpan(
        text: 'N',
        style: TextStyle(color: green, fontSize: 11),
      ),
      textDirection: TextDirection.ltr,
    )..layout();
    north.paint(
      canvas,
      center +
          rotate(Offset(0, -radius + 9)) -
          Offset(north.width / 2, north.height / 2),
    );
  }

  @override
  bool shouldRepaint(covariant RouteMap old) =>
      old.position != position ||
      old.heading != heading ||
      old.route != route ||
      old.destination != destination;
}
