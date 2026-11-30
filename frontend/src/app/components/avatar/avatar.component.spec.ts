import { TestBed } from '@angular/core/testing';
import { AvatarComponent, COULEURS_AVATAR, couleurAvatar, initiales } from './avatar.component';

describe('AvatarComponent', () => {
  it('initiales : prénom + nom, en majuscules ; "?" si inconnu', () => {
    expect(initiales('camille', 'martin')).toBe('CM');
    expect(initiales('Élodie', '')).toBe('É');
    expect(initiales(null, undefined)).toBe('?');
  });

  it('couleur stable pour une même personne, prise dans la palette', () => {
    expect(couleurAvatar('Camille Martin')).toBe(couleurAvatar('Camille Martin'));
    expect(COULEURS_AVATAR).toContain(couleurAvatar('Yanis Benali'));
  });

  function creer(photoUrl: string | null) {
    TestBed.configureTestingModule({ imports: [AvatarComponent] });
    const fixture = TestBed.createComponent(AvatarComponent);
    fixture.componentRef.setInput('prenom', 'Camille');
    fixture.componentRef.setInput('nom', 'Martin');
    fixture.componentRef.setInput('photoUrl', photoUrl);
    fixture.detectChanges();
    return fixture;
  }

  it('sans photo : affiche les initiales', () => {
    const element: HTMLElement = creer(null).nativeElement;
    expect(element.querySelector('img')).toBeNull();
    expect(element.textContent?.trim()).toBe('CM');
  });

  it("avec photo : affiche l'image ; si elle ne charge pas, repasse aux initiales", () => {
    const fixture = creer('/uploads/avatars/x.png');
    const img: HTMLImageElement = fixture.nativeElement.querySelector('img');
    expect(img.getAttribute('src')).toBe('/uploads/avatars/x.png');

    img.dispatchEvent(new Event('error'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('img')).toBeNull();
    expect(fixture.nativeElement.textContent.trim()).toBe('CM');
  });
});
