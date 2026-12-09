// Portada del inicio. Para cambiar una foto: reemplazá el archivo en public/inicio/ y actualizá
// acá el texto alternativo y el crédito (ver "Cómo cambiar las fotos" en el README).
export const SLIDES = [
  {
    image: '/inicio/hero-1.jpg',
    alt: 'Mano con un destornillador sobre un tablero eléctrico lleno de cables de colores',
    title: 'Electricidad para la obra y para tu casa',
    text: 'Compará precio y marca, y armá tu pedido de prueba.',
    action: { label: 'Ver productos', to: '/productos' },
    credit: { author: 'Pixabay', url: 'https://www.pexels.com/photo/electrician-fixing-an-opened-switchboard-257736/' },
  },
  {
    image: '/inicio/hero-2.jpg',
    alt: 'Manos con una pinza conectando los cables de unos tomacorrientes en una pared gris',
    title: 'Buscá por nombre, marca o código',
    text: 'Si ya sabés qué pieza necesitás, escribila en el buscador de arriba.',
    action: { label: 'Ir al catálogo', to: '/productos' },
    credit: { author: 'Ksenia Chernaya', url: 'https://www.pexels.com/photo/an-electrician-using-pliers-to-repair-the-ac-power-plugs-and-sockets-5691590/' },
  },
  {
    image: '/inicio/hero-3.jpg',
    alt: 'Alicate de corte con mango amarillo cortando un cable azul',
    title: 'Comprá sin crear una cuenta',
    text: 'Sumá al carrito como invitado. Si después ingresás, lo que cargaste pasa a tu carrito.',
    action: { label: 'Cómo comprar', to: '#como-comprar' },
    credit: { author: 'Tymur Khakimov', url: 'https://www.pexels.com/photo/cutting-cable-with-pliers-in-close-up-6412540/' },
  },
];
