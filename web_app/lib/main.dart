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
external JSPromise<JSBoolean> startCamera(web.HTMLVideoElement video);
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

  Future<void> scan(bool useDemo) async {
    if (busy) return;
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
          busy = false;
          status = 'Restaurant search failed. Please try again.';
        });
    }
  }

  @override
  Widget build(BuildContext context) {
    final results = restaurants;
    return Scaffold(
      appBar: AppBar(
        title: Row(
          children: [
            Image.asset('assets/dinefinder_logo.png', width: 36, height: 36),
            const SizedBox(width: 10),
            const Text(
              'DineFinder',
              style: TextStyle(fontWeight: FontWeight.bold),
            ),
          ],
        ),
      ),
      body: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 880),
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              ClipRRect(
                borderRadius: BorderRadius.circular(24),
                child: Stack(
                  children: [
                    Positioned.fill(
                      child: Image.asset(
                        'assets/home_restaurant_building.webp',
                        fit: BoxFit.cover,
                        alignment: Alignment.bottomCenter,
                      ),
                    ),
                    Container(
                      width: double.infinity,
                      padding: const EdgeInsets.all(28),
                      decoration: const BoxDecoration(
                        gradient: LinearGradient(
                          colors: [
                            Color(0xFFF1F7EE),
                            Color(0xDDF1F7EE),
                            Color(0x88F1F7EE),
                          ],
                        ),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            'Find your next meal.',
                            style: Theme.of(context).textTheme.displaySmall
                                ?.copyWith(
                                  fontFamily: 'Georgia',
                                  color: green,
                                  fontWeight: FontWeight.bold,
                                ),
                          ),
                          const SizedBox(height: 12),
                          const Text(
                            'Discover nearby restaurants, browse menus, and get walking directions.',
                            style: TextStyle(fontSize: 17, color: muted),
                          ),
                          const SizedBox(height: 20),
                          Wrap(
                            spacing: 10,
                            runSpacing: 10,
                            children: [
                              FilledButton.icon(
                                onPressed: busy ? null : () => scan(false),
                                icon: const Icon(Icons.my_location),
                                label: const Text('Scan for restaurants'),
                              ),
                              OutlinedButton(
                                onPressed: busy ? null : () => scan(true),
                                child: const Text('Try demo'),
                              ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              if (status != null)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: 12),
                  child: Semantics(liveRegion: true, child: Text(status!)),
                ),
              if (busy) const LinearProgressIndicator(),
              if (results != null) ...[
                const SizedBox(height: 24),
                Text(
                  demo ? 'Restaurants near UMSKAL' : 'Nearby restaurants',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
                Text(
                  demo
                      ? 'Demo location · ${results.length} within 1 km'
                      : '${results.length} within 1 km',
                ),
                if (results.isEmpty)
                  const Padding(
                    padding: EdgeInsets.only(top: 16),
                    child: Text('No restaurants found within 1 km.'),
                  ),
                ...results.map(
                  (restaurant) => Card(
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
                      onTap: () => Navigator.of(context).push(
                        MaterialPageRoute<void>(
                          builder: (_) => DetailsPage(
                            restaurant: restaurant,
                            start: position!,
                            demo: demo,
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ],
          ),
        ),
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
    final photo = safeImage(details?['photo_url']);
    final menus = (details?['menu_image_urls'] as List? ?? const [])
        .map(safeImage)
        .whereType<String>()
        .take(12)
        .toList();
    final hours = restaurant['opening_hours'] as String?;
    return Scaffold(
      appBar: AppBar(title: const Text('Restaurant details')),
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
  late final web.HTMLVideoElement video = web.HTMLVideoElement()
    ..muted = true
    ..playsInline = true
    ..style.width = '100%'
    ..style.height = '100%'
    ..style.objectFit = 'cover';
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
      final enabled = (await startCamera(video).toDart).toDart;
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
              'Camera unavailable. You can still follow written directions.',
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
                      HtmlElementView.fromTagName(
                        tagName: 'div',
                        onElementCreated: (element) =>
                            (element as web.HTMLDivElement).append(video),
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
            Align(
              alignment: Alignment.centerRight,
              child: SizedBox.square(
                dimension: 150,
                child: CustomPaint(
                  painter: RouteMap(
                    widget.route.points,
                    position,
                    widget.destination,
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
  RouteMap(this.route, this.position, this.destination);
  final List<Point> route;
  final Point position;
  final Point destination;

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
    Offset project(Point point) =>
        center +
        Offset(
          (point.lon - centerLon) * correction / span * radius * 1.5,
          (centerLat - point.lat) / span * radius * 1.5,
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
    north.paint(canvas, Offset(center.dx - north.width / 2, 5));
  }

  @override
  bool shouldRepaint(covariant RouteMap old) =>
      old.position != position ||
      old.route != route ||
      old.destination != destination;
}
